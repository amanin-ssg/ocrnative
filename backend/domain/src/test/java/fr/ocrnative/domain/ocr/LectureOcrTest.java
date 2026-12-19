package fr.ocrnative.domain.ocr;

import fr.ocrnative.domain.dossier.TypeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LectureOcrTest {

    private static ChampsLus champs(ValeurLue lieuDeNaissance) {
        return new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("HELENE, LOUISE"), ValeurLue.lue("14 07 1990"),
                lieuDeNaissance, ValeurLue.lue("AB12CD345"), ValeurLue.lue("03 05 2033"));
    }

    @Test
    void une_lecture_reussie_peut_avoir_un_champ_absent() {
        LectureOcr lecture = new LectureOcr.Reussie(champs(ValeurLue.absente()));

        assertThat(lecture).isInstanceOfSatisfying(LectureOcr.Reussie.class, reussie -> {
            assertThat(reussie.champs().lieuDeNaissance()).isEqualTo(ValeurLue.absente());
            assertThat(reussie.champs().nomDeNaissance()).isEqualTo(ValeurLue.lue("DUPONT"));
            assertThat(reussie.champs().prenoms()).isEqualTo(ValeurLue.lue("HELENE, LOUISE"));
            assertThat(reussie.champs().dateDeNaissance()).isEqualTo(ValeurLue.lue("14 07 1990"));
            assertThat(reussie.champs().numeroDocument()).isEqualTo(ValeurLue.lue("AB12CD345"));
            assertThat(reussie.champs().dateExpiration()).isEqualTo(ValeurLue.lue("03 05 2033"));
        });
    }

    @Test
    void la_valeur_lue_est_gardee_telle_quelle_sans_conversion() {
        assertThat(ValeurLue.lue("14 07 1990")).isInstanceOfSatisfying(ValeurLue.Lue.class,
                lue -> assertThat(lue.texte()).isEqualTo("14 07 1990"));
        assertThat(ValeurLue.lue("  Hélène ,louise ")).isInstanceOfSatisfying(ValeurLue.Lue.class,
                lue -> assertThat(lue.texte()).isEqualTo("  Hélène ,louise "));
    }

    @Test
    void absente_et_illisible_sont_des_valeurs_distinctes() {
        assertThat(ValeurLue.absente()).isNotEqualTo(ValeurLue.illisible());
    }

    @Test
    void une_valeur_lue_vide_est_refusee_car_c_est_une_valeur_absente() {
        assertThatThrownBy(() -> ValeurLue.lue(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValeurLue.lue("   ")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Absente");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00A0", "\u202F", "\uFEFF", "\u2003\t\n", " \u00A0\uFEFF "})
    void un_texte_lu_fait_seulement_d_espaces_unicode_est_refuse(String espaces) {
        assertThatThrownBy(() -> ValeurLue.lue(espaces)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void le_texte_lu_n_apparait_pas_dans_les_journaux() {
        assertThat(ValeurLue.lue("AB12CD345").toString())
                .doesNotContain("AB12CD345")
                .contains("9 caractères");
    }

    @Test
    void deux_documents_de_meme_type_et_meme_contenu_sont_egaux_sans_montrer_le_contenu() {
        DocumentALire document = new DocumentALire(TypeDocument.PNG, new byte[]{1, 2, 3});

        assertThat(document).isEqualTo(new DocumentALire(TypeDocument.PNG, new byte[]{1, 2, 3}))
                .hasSameHashCodeAs(new DocumentALire(TypeDocument.PNG, new byte[]{1, 2, 3}))
                .isNotEqualTo(new DocumentALire(TypeDocument.PNG, new byte[]{1, 2, 4}))
                .isNotEqualTo(new DocumentALire(TypeDocument.JPEG, new byte[]{1, 2, 3}));
        assertThat(document.toString()).isEqualTo("DocumentALire[type=PNG, octets=3]");
    }

    @ParameterizedTest
    @CsvSource({
            "DOCUMENT_NON_RECONNU, false",
            "FOURNISSEUR_INDISPONIBLE, true",
            "DELAI_DEPASSE, true"
    })
    void chaque_cause_d_echec_dit_si_elle_est_relancable(CauseEchecOcr cause, boolean relancable) {
        assertThat(cause.relancable()).isEqualTo(relancable);
    }

    @Test
    void une_lecture_reussie_porte_toujours_les_6_champs() {
        assertThatThrownBy(() -> new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("HELENE"),
                ValeurLue.lue("14 07 1990"), ValeurLue.lue("LYON (69)"), null, ValeurLue.lue("03 05 2033")))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("numeroDocument");
    }

    @Test
    void une_lecture_reussie_a_ses_champs_et_un_echec_sa_cause() {
        assertThatThrownBy(() -> new LectureOcr.Reussie(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LectureOcr.Echouee(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void le_document_a_lire_porte_son_type_et_son_contenu_eventuellement_vide() {
        DocumentALire document = new DocumentALire(TypeDocument.PNG, new byte[0]);

        assertThat(document.type()).isEqualTo(TypeDocument.PNG);
        assertThat(document.contenu()).isEmpty();
        assertThatThrownBy(() -> new DocumentALire(null, new byte[0])).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DocumentALire(TypeDocument.PNG, null)).isInstanceOf(NullPointerException.class);
    }
}
