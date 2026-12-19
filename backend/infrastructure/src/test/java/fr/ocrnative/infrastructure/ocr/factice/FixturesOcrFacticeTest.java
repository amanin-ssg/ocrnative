package fr.ocrnative.infrastructure.ocr.factice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FixturesOcrFacticeTest {

    @Test
    void les_4_fixtures_et_les_3_empreintes_sont_chargees() {
        FixturesOcrFactice fixtures = FixturesOcrFactice.charger("ocr-factice");

        assertThat(fixtures.lectures()).containsOnlyKeys(CasFactice.values());
        assertThat(fixtures.casParEmpreinte()).hasSize(3)
                .containsValues(CasFactice.CONFORME, CasFactice.ECARTS, CasFactice.ECHEC);
    }

    @Test
    void une_fixture_sans_le_numero_du_document_est_refusee_en_la_nommant() {
        assertThatThrownBy(() -> FixturesOcrFactice.charger("ocr-factice-mal-forme"))
                .isInstanceOf(FixtureOcrInvalide.class)
                .hasMessageContaining("ecarts.json")
                .hasMessageContaining("numeroDocument");
    }

    @Test
    void une_fixture_absente_est_refusee_en_la_nommant() {
        assertThatThrownBy(() -> FixturesOcrFactice.charger("ocr-factice-incomplet"))
                .isInstanceOf(FixtureOcrInvalide.class)
                .hasMessageContaining("indisponible.json");
    }

    @Test
    void une_empreinte_vers_un_cas_inconnu_est_refusee() {
        assertThatThrownBy(() -> FixturesOcrFactice.charger("ocr-factice-cas-inconnu"))
                .isInstanceOf(FixtureOcrInvalide.class)
                .hasMessageContaining("correspondances.json")
                .hasMessageContaining("magique");
    }
}
