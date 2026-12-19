package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.ocr.factice.OcrFactice;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class OcrConfigurationTest {

    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withUserConfiguration(OcrConfiguration.class)
            .withBean(AnalysePdfBox.class);

    @Test
    void le_faux_fournisseur_demarre_avec_ses_fixtures() {
        contexte.run(demarre -> assertThat(demarre).hasSingleBean(OcrProvider.class)
                .getBean(OcrProvider.class).isInstanceOf(OcrFactice.class));
    }

    @Test
    void une_fixture_mal_formee_fait_echouer_le_demarrage_en_la_nommant() {
        contexte.withPropertyValues("ocrnative.ocr.factice.repertoire=ocr-factice-mal-forme")
                .run(demarre -> assertThat(demarre).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("ecarts.json"));
    }

    @Test
    void un_cas_par_defaut_inconnu_fait_echouer_le_demarrage() {
        contexte.withPropertyValues("ocrnative.ocr.factice.cas-par-defaut=magique")
                .run(demarre -> assertThat(demarre).hasFailed());
    }

    @Test
    void sans_propriete_le_fournisseur_est_le_faux() {
        contexte.run(demarre -> assertThat(demarre).getBean(OcrProvider.class).isInstanceOf(OcrFactice.class));
    }

    @Test
    void le_faux_fournisseur_se_choisit_par_son_nom() {
        contexte.withPropertyValues("ocrnative.ocr.fournisseur=factice")
                .run(demarre -> assertThat(demarre).hasSingleBean(OcrProvider.class)
                        .getBean(OcrProvider.class).isInstanceOf(OcrFactice.class));
    }

    @Test
    void un_fournisseur_inconnu_fait_echouer_le_demarrage_en_listant_les_valeurs_possibles() {
        contexte.withPropertyValues("ocrnative.ocr.fournisseur=magique")
                .run(demarre -> assertThat(demarre).hasFailed()
                        .getFailure().rootCause()
                        .hasMessage("Fournisseur OCR inconnu : magique. Valeurs possibles : factice"));
    }

    @Test
    void le_nom_du_fournisseur_ignore_la_casse_et_les_espaces_d_un_fichier_env() {
        contexte.withPropertyValues("ocrnative.ocr.fournisseur= Factice ")
                .run(demarre -> assertThat(demarre).getBean(OcrProvider.class).isInstanceOf(OcrFactice.class));
    }
}
