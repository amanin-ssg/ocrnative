package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Objects;

/** Cas d'usage {@link ValiderDossier} (#134). */
public class ValidationDUnDossier implements ValiderDossier {

    private final ValidationsDossiers validations;
    private final DetailsDossiers details;
    private final Horloge horloge;

    public ValidationDUnDossier(ValidationsDossiers validations, DetailsDossiers details, Horloge horloge) {
        this.validations = Objects.requireNonNull(validations, "validations");
        this.details = Objects.requireNonNull(details, "details");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    @Override
    public ResultatValidationDossier valider(NumeroDossier numero, DecisionAgent decision) {
        throw new UnsupportedOperationException("#134");
    }
}
