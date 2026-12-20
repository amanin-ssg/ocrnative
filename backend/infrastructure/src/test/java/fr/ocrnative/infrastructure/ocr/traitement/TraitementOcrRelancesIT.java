package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.SuiviOcr;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Relances (US-8.4, #83) : le faux fournisseur est indisponible pour toute carte qui n'est pas une image de démo.
 * Délai entre essais réduit à 1 s pour le test (10 s en démo).
 */
@IntegrationTest
@TestPropertySource(properties = {"ocrnative.ocr.traitement.actif=true", "ocrnative.ocr.traitement.periode=200ms",
        "ocrnative.ocr.traitement.delai-entre-essais=1s", "ocrnative.ocr.factice.delai=0s",
        "ocrnative.ocr.factice.cas-par-defaut=indisponible"})
@DirtiesContext
@ExtendWith(OutputCaptureExtension.class)
class TraitementOcrRelancesIT {

    @Autowired
    private DeposerDossier depot;

    @Autowired
    private DossiersJdbc dossiers;

    @Test
    void un_fournisseur_indisponible_donne_3_essais_puis_OCR_ECHEC(CapturedOutput journal) {
        // une image de démo a son propre cas : celle-ci n'en est pas une, donc le faux rejoue le cas par défaut
        NumeroDossier numero = DepotsDeDemo.deposer(depot, DepotsDeDemo.pngQuelconque());

        await().atMost(Duration.ofSeconds(20))
                .until(() -> dossiers.parNumero(numero).orElseThrow().statut() == StatutDossier.OCR_ECHEC);

        assertThat(dossiers.parNumero(numero).orElseThrow().ocr()).isInstanceOfSatisfying(SuiviOcr.EnEchec.class, echec -> {
            assertThat(echec.essais()).isEqualTo(3);
            assertThat(echec.cause()).isEqualTo(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE);
        });
        String prefixe = "Lecture OCR : dossier " + numero.valeur();
        assertThat(journal.getOut())
                .contains(prefixe + " SOUMIS, essai 1, cause FOURNISSEUR_INDISPONIBLE")
                .contains(prefixe + " SOUMIS, essai 2, cause FOURNISSEUR_INDISPONIBLE")
                .contains(prefixe + " OCR_ECHEC, essai 3, cause FOURNISSEUR_INDISPONIBLE")
                .doesNotContain(DepotsDeDemo.DONNEES_PERSONNELLES);
    }
}
