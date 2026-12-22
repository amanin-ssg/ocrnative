package fr.ocrnative.domain.decision;

import java.time.Instant;

/** Règles de recevabilité de la décision de l'agent (#133). */
public final class Decision {

    private Decision() {
    }

    public static ResultatDecision decider(DossierADecider dossier, DecisionAgent decision, Instant maintenant) {
        return new ResultatDecision.Refusee(java.util.List.of());
    }
}
