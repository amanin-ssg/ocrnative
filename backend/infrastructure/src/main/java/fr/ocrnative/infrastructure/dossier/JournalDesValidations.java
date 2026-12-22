package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Objects;

/** Journalise chaque validation réussie (#134), sans aucune valeur d'identité. */
class JournalDesValidations implements ValiderDossier {

    private final ValiderDossier validation;

    JournalDesValidations(ValiderDossier validation) {
        this.validation = Objects.requireNonNull(validation, "validation");
    }

    @Override
    public ResultatValidationDossier valider(NumeroDossier numero, DecisionAgent decision) {
        return validation.valider(numero, decision);
    }
}
