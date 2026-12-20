package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Traitement désactivé (configuration commune des tests d'intégration) : un dossier déposé reste SOUMIS. */
@IntegrationTest
class TraitementOcrDesactiveIT {

    @Autowired
    private DeposerDossier depot;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private ApplicationContext contexte;

    @Test
    void un_dossier_depose_reste_SOUMIS_quand_le_traitement_est_desactive() {
        NumeroDossier numero = DepotsDeDemo.deposer(depot, "carte-conforme.png");

        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(3))
                .until(() -> dossiers.parNumero(numero).orElseThrow().statut() == StatutDossier.SOUMIS);
        assertThat(contexte.getBeansOfType(PlanificationTraitementOcr.class)).isEmpty();
    }
}
