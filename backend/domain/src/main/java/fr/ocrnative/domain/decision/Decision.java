package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.Verdict;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Règles de recevabilité de la décision de l'agent (#133).
 * <ul>
 *     <li>OCR_TERMINE comparé : un champ conforme retient la saisie sans action. Une lecture y est refusée
 *     (CHOIX_INATTENDU), une correction aussi, sauf si la saisie seule est refusée par les règles à la date de dépôt ;
 *     une carte expirée au dépôt reste refusée (DOCUMENT_EXPIRE), correction ou non (BO, #144). Chaque écart doit être
 *     tranché, et
 *     la lecture ne se retient que si elle existe.</li>
 *     <li>OCR_ECHEC : la saisie est retenue sauf correction, et le contrôle manuel doit être attesté.</li>
 *     <li>Toute valeur retenue (saisie, lecture ou correction) passe par les règles de la saisie usager
 *     ({@link IdentiteDeclaree#valider}), règles croisées comprises (E2), à la date de dépôt (E1).</li>
 * </ul>
 * La comparaison figée (#9) est lue, jamais recalculée ni modifiée.
 */
public final class Decision {

    private static final DateTimeFormatter JJ_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    /** Une date lue ou saisie s'écrit en trois parties séparées (espaces, barres obliques, points ou traits d'union). */
    private static final Pattern SEPARATEURS_DE_DATE = Pattern.compile("[\\s/.-]+", Pattern.UNICODE_CHARACTER_CLASS);

    private Decision() {
    }

    public static ResultatDecision decider(DossierADecider dossier, DecisionAgent decision, Instant maintenant) {
        Objects.requireNonNull(dossier, "dossier");
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(maintenant, "maintenant");
        if (dossier.statut() == StatutDossier.VALIDE) {
            return new ResultatDecision.NonValidable(CodeErreur.DOSSIER_DEJA_VALIDE);
        }
        boolean enEchec = dossier.statut() == StatutDossier.OCR_ECHEC;
        boolean compare = dossier.statut() == StatutDossier.OCR_TERMINE && dossier.comparaison().isPresent();
        if (!enEchec && !compare) {
            return new ResultatDecision.NonValidable(CodeErreur.DOSSIER_NON_VALIDABLE);
        }

        Map<Champ, CodeErreur> refusSaisie = compare ? refusDeLaSaisie(dossier) : Map.of();
        Map<Champ, Candidate> candidates = new EnumMap<>(Champ.class);
        Map<Champ, CodeErreur> erreurs = new EnumMap<>(Champ.class);
        for (Champ champ : ComparaisonIdentite.CHAMPS_COMPARES) {
            Optional<ComparaisonChamp> compareDuChamp = dossier.comparaison().map(comparaison -> comparaison.champ(champ));
            String saisie = compareDuChamp.map(ComparaisonChamp::saisie).orElse(dossier.saisies().get(champ));
            Optional<String> lue = compareDuChamp.flatMap(ComparaisonChamp::lue);
            Choix choix = decision.choix().get(champ);
            boolean conforme = compareDuChamp.map(ComparaisonChamp::verdict).filter(Verdict.CONFORME::equals).isPresent();
            if (conforme && choix != null && !(choix instanceof Choix.RetenirSaisie)) {
                // #144 : un champ conforme retient la saisie, sans action de l'agent, sauf à corriger une saisie
                // elle-même refusée par les règles (à la date de dépôt) ; une carte expirée au dépôt ne se rattrape
                // pas : la saisie est alors gardée, et le refus est DOCUMENT_EXPIRE.
                boolean correction = choix instanceof Choix.Corriger;
                if (correction && refusSaisie.containsValue(CodeErreur.DOCUMENT_EXPIRE)) {
                    choix = new Choix.RetenirSaisie();
                } else if (!correction || !corrigeable(champ, refusSaisie)) {
                    erreurs.put(champ, CodeErreur.CHOIX_INATTENDU);
                    continue;
                }
            }
            if (choix == null) {
                boolean ecart = compareDuChamp.map(ComparaisonChamp::verdict).orElse(Verdict.CONFORME) == Verdict.EN_ERREUR;
                if (ecart) {
                    erreurs.put(champ, CodeErreur.CHOIX_OBLIGATOIRE);
                    continue;
                }
                choix = new Choix.RetenirSaisie();
            }
            switch (choix) {
                case Choix.RetenirSaisie retenirSaisie ->
                        candidates.put(champ, new Candidate(OrigineValeur.SAISIE, saisie, Optional.empty()));
                case Choix.RetenirLecture retenirLecture -> {
                    if (lue.isEmpty()) {
                        erreurs.put(champ, CodeErreur.LECTURE_INDISPONIBLE);
                    } else {
                        candidates.put(champ, new Candidate(OrigineValeur.LECTURE, lue.get(), Optional.empty()));
                    }
                }
                case Choix.Corriger(Correction.Texte(String brute)) ->
                        candidates.put(champ, new Candidate(OrigineValeur.CORRECTION, brute, Optional.of(brute)));
                case Choix.Corriger(Correction.Date(SaisieDate brute)) -> candidates.put(champ,
                        new Candidate(OrigineValeur.CORRECTION, brute, Optional.of(joindre(brute))));
            }
        }

        // une date lue ou saisie qui ne s'écrit pas en trois parties est mal formée, comme une saisie usager
        Map<Champ, SaisieDate> dates = new EnumMap<>(Champ.class);
        for (Champ champ : DecisionAgent.DATES) {
            Candidate candidate = candidates.get(champ);
            if (candidate != null) {
                Optional<SaisieDate> date = candidate.enDate();
                if (date.isEmpty()) {
                    candidates.remove(champ);
                    erreurs.put(champ, CodeErreur.DATE_MAL_FORMEE);
                } else {
                    dates.put(champ, date.get());
                }
            }
        }

        SaisieIdentite retenue = new SaisieIdentite(texte(candidates, Champ.NOM_DE_NAISSANCE), null,
                texte(candidates, Champ.PRENOMS), dates.get(Champ.DATE_DE_NAISSANCE),
                texte(candidates, Champ.LIEU_DE_NAISSANCE), texte(candidates, Champ.NUMERO_DOCUMENT),
                dates.get(Champ.DATE_EXPIRATION));
        ResultatValidation validation = IdentiteDeclaree.valider(retenue, aLaDateDe(dossier.soumisLe()));
        if (validation instanceof ResultatValidation.Invalide invalide) {
            // un champ déjà en erreur (choix, lecture) n'a pas de valeur : son « OBLIGATOIRE » n'a pas de sens
            invalide.erreurs().forEach(erreur -> erreurs.putIfAbsent(erreur.champ(), erreur.code()));
        }

        List<ErreurDeSaisie> refus = new ArrayList<>();
        ComparaisonIdentite.CHAMPS_COMPARES.stream().filter(erreurs::containsKey)
                .forEach(champ -> refus.add(new ErreurDeSaisie(champ, erreurs.get(champ))));
        if (enEchec && !decision.controleManuelAtteste()) {
            refus.add(new ErreurDeSaisie(Champ.CONTROLE_MANUEL, CodeErreur.CONTROLE_MANUEL_OBLIGATOIRE));
        }
        if (!refus.isEmpty()) {
            return new ResultatDecision.Refusee(refus);
        }

        IdentiteDeclaree identite = ((ResultatValidation.Valide) validation).identite();
        Map<Champ, String> normalisees = Map.of(
                Champ.NOM_DE_NAISSANCE, identite.nomDeNaissance().valeur(),
                Champ.PRENOMS, identite.prenoms().valeur(),
                Champ.DATE_DE_NAISSANCE, JJ_MM_AAAA.format(identite.dateDeNaissance().valeur()),
                Champ.LIEU_DE_NAISSANCE, identite.lieuDeNaissance().valeur(),
                Champ.NUMERO_DOCUMENT, identite.numeroDocument().valeur(),
                Champ.DATE_EXPIRATION, JJ_MM_AAAA.format(identite.dateExpiration().valeur()));
        List<ValeurRetenue> valeurs = ComparaisonIdentite.CHAMPS_COMPARES.stream()
                .map(champ -> new ValeurRetenue(champ, candidates.get(champ).origine(), normalisees.get(champ),
                        candidates.get(champ).correctionBrute()))
                .toList();
        return new ResultatDecision.Acceptee(dossier.numero(), maintenant, valeurs);
    }

    /** Valeur proposée pour un champ, avant les règles de la saisie : un texte, ou une date en jour / mois / année. */
    private record Candidate(OrigineValeur origine, Object brute, Optional<String> correctionBrute) {

        Optional<SaisieDate> enDate() {
            if (brute instanceof SaisieDate date) {
                return Optional.of(date);
            }
            String[] parties = SEPARATEURS_DE_DATE.split(((String) brute).strip());
            return parties.length == 3 ? Optional.of(new SaisieDate(parties[0], parties[1], parties[2])) : Optional.empty();
        }
    }

    /** Les refus que la saisie seule recevrait des règles, à la date de dépôt (#144). */
    private static Map<Champ, CodeErreur> refusDeLaSaisie(DossierADecider dossier) {
        Map<Champ, Candidate> saisies = new EnumMap<>(Champ.class);
        for (Champ champ : ComparaisonIdentite.CHAMPS_COMPARES) {
            String saisie = dossier.comparaison().map(comparaison -> comparaison.champ(champ).saisie())
                    .orElse(dossier.saisies().get(champ));
            saisies.put(champ, new Candidate(OrigineValeur.SAISIE, saisie, Optional.empty()));
        }
        SaisieIdentite saisie = new SaisieIdentite(texte(saisies, Champ.NOM_DE_NAISSANCE), null,
                texte(saisies, Champ.PRENOMS), saisies.get(Champ.DATE_DE_NAISSANCE).enDate().orElse(null),
                texte(saisies, Champ.LIEU_DE_NAISSANCE), texte(saisies, Champ.NUMERO_DOCUMENT),
                saisies.get(Champ.DATE_EXPIRATION).enDate().orElse(null));
        Map<Champ, CodeErreur> refus = new EnumMap<>(Champ.class);
        if (IdentiteDeclaree.valider(saisie, aLaDateDe(dossier.soumisLe())) instanceof ResultatValidation.Invalide invalide) {
            invalide.erreurs().forEach(erreur -> refus.putIfAbsent(erreur.champ(), erreur.code()));
        }
        return refus;
    }

    /** Un champ conforme se corrige si sa saisie est refusée ; une règle croisée (E2) ouvre les deux dates. */
    private static boolean corrigeable(Champ champ, Map<Champ, CodeErreur> refusSaisie) {
        return refusSaisie.containsKey(champ) || DecisionAgent.DATES.contains(champ)
                && refusSaisie.get(Champ.DATE_EXPIRATION) == CodeErreur.EXPIRATION_AVANT_NAISSANCE;
    }

    private static String texte(Map<Champ, Candidate> candidates, Champ champ) {
        Candidate candidate = candidates.get(champ);
        return candidate == null ? null : (String) candidate.brute();
    }

    private static String joindre(SaisieDate date) {
        return date.jour() + "/" + date.mois() + "/" + date.annee();
    }

    /** Horloge figée au jour du dépôt, à Paris : référence des règles de date (E1). */
    private static Horloge aLaDateDe(LocalDate depot) {
        Instant midi = depot.atTime(LocalTime.NOON).atZone(Horloge.PARIS).toInstant();
        return () -> midi;
    }
}
