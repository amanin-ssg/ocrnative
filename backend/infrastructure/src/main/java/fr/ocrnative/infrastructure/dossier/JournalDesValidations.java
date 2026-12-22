package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

/** Journalise chaque validation réussie (#134), sans aucune valeur d'identité. */
class JournalDesValidations implements ValiderDossier {

    private static final Logger JOURNAL = LoggerFactory.getLogger(JournalDesValidations.class);

    private final ValiderDossier validation;

    JournalDesValidations(ValiderDossier validation) {
        this.validation = Objects.requireNonNull(validation, "validation");
    }

    @Override
    public ResultatValidationDossier valider(NumeroDossier numero, DecisionAgent decision) {
        ResultatValidationDossier resultat = validation.valider(numero, decision);
        if (resultat instanceof ResultatValidationDossier.Validee(DetailDossier detail)) {
            List<ValeurRetenue> valeurs = detail.validation().orElseThrow().valeurs();
            JOURNAL.info("Dossier {} validé : {} correction(s), {} lecture(s) retenue(s)", numero.valeur(),
                    compter(valeurs, OrigineValeur.CORRECTION), compter(valeurs, OrigineValeur.LECTURE));
        }
        return resultat;
    }

    private static long compter(List<ValeurRetenue> valeurs, OrigineValeur origine) {
        return valeurs.stream().filter(valeur -> valeur.origine() == origine).count();
    }
}
