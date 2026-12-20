package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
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

    /** Les lectures perdues sont abandonnées d'abord : relancées, elles attendent le délai entre essais. */
    @Override
    public List<TransitionOcr> traiterUnCycle() {
        List<TransitionOcr> transitions = new ArrayList<>();
        Instant maintenant = horloge.maintenant();
        for (Dossier perdu : dossiers.lecturesCommenceesAvant(maintenant.minus(regles.delaiAbandon()))) {
            enregistrer(perdu.abandonner(maintenant, regles), Optional.of(CauseEchecOcr.DELAI_DEPASSE), transitions);
        }
        List<Dossier> reserves = dossiers.reserverPourLecture(maintenant, lot);
        reserves.forEach(reserve -> transitions.add(transition(reserve, Optional.empty())));
        for (Dossier reserve : reserves) {
            LectureOcr lecture = lire(reserve);
            Optional<CauseEchecOcr> cause = lecture instanceof LectureOcr.Echouee echouee
                    ? Optional.of(echouee.cause()) : Optional.empty();
            enregistrer(reserve.enregistrerLecture(lecture, horloge.maintenant(), regles), cause, transitions);
        }
        return transitions;
    }

    private LectureOcr lire(Dossier dossier) {
        byte[] contenu;
        try {
            contenu = stockage.lire(dossier.piece().reference());
        } catch (PieceIntrouvable introuvable) {
            return new LectureOcr.Echouee(CauseEchecOcr.PIECE_INTROUVABLE);
        }
        try {
            LectureOcr lecture = ocr.lire(new DocumentALire(dossier.piece().type(), contenu));
            return lecture != null ? lecture : new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE);
        } catch (RuntimeException horsContrat) {
            // Le port ne doit jamais lever d'exception : par sécurité, la panne est traitée comme passagère.
            return new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE);
        }
    }

    private void enregistrer(Dossier issue, Optional<CauseEchecOcr> cause, List<TransitionOcr> transitions) {
        if (dossiers.enregistrerIssueDeLecture(issue)) {
            transitions.add(transition(issue, cause));
        }
    }

    private static TransitionOcr transition(Dossier dossier, Optional<CauseEchecOcr> cause) {
        return new TransitionOcr(dossier.numero(), dossier.statut(), dossier.ocr().essais(), cause);
    }
}
