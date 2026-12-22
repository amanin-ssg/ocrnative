package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.decision.Decision;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cas d'usage {@link ValiderDossier} (#134) : lit le dossier, fait juger la décision par le domaine (#133), puis
 * l'enregistre si elle est recevable et relit le détail. L'écriture est conditionnée au statut lu : si une autre
 * validation passe entre-temps (deux onglets, double clic), le résultat est DOSSIER_DEJA_VALIDE, sans rien écrire.
 */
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
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(decision, "decision");
        Optional<DossierADecider> lu = validations.aDecider(numero);
        if (lu.isEmpty()) {
            return new ResultatValidationDossier.DossierInconnu();
        }
        return switch (Decision.decider(lu.get(), decision, horloge.maintenant())) {
            case ResultatDecision.Refusee(List<ErreurDeSaisie> erreurs) -> new ResultatValidationDossier.Refusee(erreurs);
            case ResultatDecision.NonValidable(CodeErreur code) -> new ResultatValidationDossier.NonValidable(code);
            case ResultatDecision.Acceptee acceptee -> validations.enregistrer(lu.get(), acceptee)
                    ? new ResultatValidationDossier.Validee(details.detail(numero).orElseThrow(
                            () -> new IllegalStateException("Dossier validé introuvable à la relecture : " + numero)))
                    // une autre validation est passée entre la lecture et l'écriture
                    : new ResultatValidationDossier.NonValidable(CodeErreur.DOSSIER_DEJA_VALIDE);
        };
    }
}
