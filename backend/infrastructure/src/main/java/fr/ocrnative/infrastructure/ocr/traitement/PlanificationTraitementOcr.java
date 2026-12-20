package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.ComparaisonEnregistree;
import fr.ocrnative.application.port.in.EvenementDeLecture;
import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.in.TransitionOcr;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Objects;

/**
 * Lance un cycle de traitement à intervalle fixe. Le délai court entre la fin d'un cycle et le début du suivant :
 * deux cycles ne se chevauchent jamais dans une même instance. Chaque transition est journalisée en INFO,
 * sans aucune donnée d'identité ni valeur lue : numéro du dossier, statut, essai et cause seulement ; de même
 * chaque comparaison enregistrée, avec le seul nombre de champs en erreur (#94).
 */
class PlanificationTraitementOcr {

    private static final Logger JOURNAL = LoggerFactory.getLogger(PlanificationTraitementOcr.class);

    private final TraiterDossiersEnAttente traitement;

    PlanificationTraitementOcr(TraiterDossiersEnAttente traitement) {
        this.traitement = Objects.requireNonNull(traitement, "traitement");
    }

    @Scheduled(fixedDelayString = "${" + ProprietesTraitementOcr.PREFIXE + ".periode:5s}",
            initialDelayString = "${" + ProprietesTraitementOcr.PREFIXE + ".periode:5s}")
    void unCycle() {
        try {
            traitement.traiterUnCycle(PlanificationTraitementOcr::journaliser);
        } catch (RuntimeException echec) {
            // base indisponible, par exemple : le cycle suivant réessaiera ; les lectures en cours seront abandonnées
            JOURNAL.warn("Lecture OCR : cycle interrompu ({})", echec.getClass().getSimpleName());
        }
    }

    private static void journaliser(EvenementDeLecture evenement) {
        switch (evenement) {
            case TransitionOcr transition -> journaliser(transition);
            // #94 : le nombre de champs en erreur seulement, jamais une valeur saisie ou lue
            case ComparaisonEnregistree comparaison -> JOURNAL.info("Dossier {} comparé : {} champ(s) en erreur",
                    comparaison.numero().valeur(), comparaison.champsEnErreur());
        }
    }

    private static void journaliser(TransitionOcr transition) {
        String cause = transition.cause().map(c -> ", cause " + c).orElse("");
        if (transition.anomalie().isPresent()) {
            JOURNAL.warn("Lecture OCR : dossier {} {}, essai {}{}, anomalie de l'adaptateur : {}",
                    transition.numero().valeur(), transition.statut(), transition.essais(), cause,
                    transition.anomalie().get());
            return;
        }
        JOURNAL.info("Lecture OCR : dossier {} {}, essai {}{}", transition.numero().valeur(), transition.statut(),
                transition.essais(), cause);
    }
}
