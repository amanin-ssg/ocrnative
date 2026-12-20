package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ComparaisonEnregistree;
import fr.ocrnative.application.port.in.EvenementDeLecture;
import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.ReglesDeLecture;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Cas d'usage {@link TraiterDossiersEnAttente} (#81). Aucune transaction n'est ouverte ici : chaque appel au port
 * {@link Dossiers} est court et validé aussitôt, et la lecture (fichier puis fournisseur) se fait entre deux.
 * Une issue arrivée trop tard est ignorée par {@link Dossiers#enregistrerIssueDeLecture(Dossier)}.
 */
public class TraitementDesDossiersEnAttente implements TraiterDossiersEnAttente {

    private final Dossiers dossiers;
    private final StockageDocument stockage;
    private final OcrProvider ocr;
    private final Horloge horloge;
    private final ReglesDeLecture regles;
    private final int lot;

    public TraitementDesDossiersEnAttente(Dossiers dossiers, StockageDocument stockage, OcrProvider ocr,
                                          Horloge horloge, ReglesDeLecture regles, int lot) {
        this.dossiers = Objects.requireNonNull(dossiers, "dossiers");
        this.stockage = Objects.requireNonNull(stockage, "stockage");
        this.ocr = Objects.requireNonNull(ocr, "ocr");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
        this.regles = Objects.requireNonNull(regles, "regles");
        if (lot < 1) {
            throw new IllegalArgumentException("Un lot compte au moins un dossier : " + lot);
        }
        this.lot = lot;
    }

    /**
     * Les lectures perdues sont abandonnées d'abord : relancées, elles attendent le délai entre essais. Puis jusqu'à
     * {@code lot} dossiers lus avant #94 reçoivent leur comparaison (rattrapage).
     * Enfin jusqu'à {@code lot} dossiers sont lus, chacun réservé au moment où sa lecture commence : un lot lent
     * ne fait pas abandonner les dossiers qui attendent encore leur tour. Une interruption (arrêt de l'application)
     * termine le cycle avant la lecture suivante.
     */
    @Override
    public List<EvenementDeLecture> traiterUnCycle(Consumer<? super EvenementDeLecture> aChaqueEvenement) {
        List<EvenementDeLecture> evenements = new ArrayList<>();
        // chaque événement est annoncé dès qu'il est enregistré, pas à la fin du cycle (#90)
        Consumer<EvenementDeLecture> annoncer = evenement -> {
            evenements.add(evenement);
            aChaqueEvenement.accept(evenement);
        };
        Instant debutDuCycle = horloge.maintenant();
        for (Dossier perdu : dossiers.lecturesCommenceesAvant(debutDuCycle.minus(regles.delaiAbandon()))) {
            enregistrer(perdu.abandonner(debutDuCycle, regles), new Lecture(
                    new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE), Optional.empty()), annoncer);
        }
        // rattrapage des dossiers lus avant #94 : comparés sans être relus
        for (Dossier luSansComparaison : dossiers.terminesSansComparaison(lot)) {
            ComparaisonIdentite comparaison = luSansComparaison.comparer().orElseThrow();
            if (dossiers.enregistrerComparaison(luSansComparaison, comparaison)) {
                annoncer.accept(new ComparaisonEnregistree(luSansComparaison.numero(), comparaison.nombreDErreurs()));
            }
        }
        for (int i = 0; i < lot && !Thread.currentThread().isInterrupted(); i++) {
            Optional<Dossier> reserve = dossiers.reserverPourLecture(horloge.maintenant(), 1).stream().findFirst();
            if (reserve.isEmpty()) {
                break;
            }
            annoncer.accept(new TransitionOcr(reserve.get().numero(), reserve.get().statut(), reserve.get().ocr().essais(),
                    Optional.empty()));
            Lecture lecture = lire(reserve.get());
            enregistrer(reserve.get().enregistrerLecture(lecture.resultat(), horloge.maintenant(), regles), lecture, annoncer);
        }
        return evenements;
    }

    /** Résultat d'une lecture et, si l'adaptateur est sorti de son contrat, la nature de l'anomalie. */
    private record Lecture(LectureOcr resultat, Optional<String> anomalie) {
    }

    private Lecture lire(Dossier dossier) {
        byte[] contenu;
        try {
            contenu = stockage.lire(dossier.piece().reference());
        } catch (PieceIntrouvable introuvable) {
            return new Lecture(new LectureOcr.Echouee(CauseEchecOcr.PIECE_INTROUVABLE), Optional.empty());
        }
        LectureOcr indisponible = new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE);
        try {
            LectureOcr lecture = ocr.lire(new DocumentALire(dossier.piece().type(), contenu));
            return lecture != null
                    ? new Lecture(lecture, Optional.empty())
                    : new Lecture(indisponible, Optional.of("réponse vide"));
        } catch (RuntimeException horsContrat) {
            // Le port ne doit jamais lever d'exception : par sécurité, la panne est traitée comme passagère.
            // Seule la classe est gardée : le message pourrait contenir des valeurs lues.
            return new Lecture(indisponible, Optional.of(horsContrat.getClass().getSimpleName()));
        }
    }

    private void enregistrer(Dossier issue, Lecture lecture, Consumer<EvenementDeLecture> annoncer) {
        Optional<ComparaisonIdentite> comparaison = issue.comparer();
        if (dossiers.enregistrerIssueDeLecture(issue, comparaison)) {
            Optional<CauseEchecOcr> cause = lecture.resultat() instanceof LectureOcr.Echouee echouee
                    ? Optional.of(echouee.cause()) : Optional.empty();
            annoncer.accept(new TransitionOcr(issue.numero(), issue.statut(), issue.ocr().essais(), cause,
                    lecture.anomalie()));
            comparaison.ifPresent(compare ->
                    annoncer.accept(new ComparaisonEnregistree(issue.numero(), compare.nombreDErreurs())));
        }
    }
}
