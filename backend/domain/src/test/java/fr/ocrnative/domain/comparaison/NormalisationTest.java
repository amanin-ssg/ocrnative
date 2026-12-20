package fr.ocrnative.domain.comparaison;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NormalisationTest {

    @Test
    void un_texte_est_compose_puis_debarrasse_de_ses_accents() {
        // « e » suivi d'un accent aigu combinant (forme décomposée) et « é » précomposé donnent le même résultat
        assertThat(Normalisation.texte("He\u0301le\u0300ne")).isEqualTo("HELENE");
        assertThat(Normalisation.texte("Hélène")).isEqualTo("HELENE");
    }

    @Test
    void les_ligatures_sont_developpees_avant_la_mise_en_majuscules() {
        assertThat(Normalisation.texte("Lœuvre Æsir œ")).isEqualTo("LOEUVRE AESIR OE");
    }

    @Test
    void l_apostrophe_typographique_devient_droite() {
        assertThat(Normalisation.texte("d’Artagnan")).isEqualTo("D'ARTAGNAN");
    }

    @Test
    void les_variantes_de_l_apostrophe_deviennent_droites() {
        assertThat(Normalisation.texte("d\u02BCA d\u2018B d\u00B4C")).isEqualTo("D'A D'B D'C");
    }

    @Test
    void les_variantes_du_trait_d_union_et_le_signe_moins_deviennent_un_trait_d_union() {
        assertThat(Normalisation.texte("a\u2010b\u2011c\u2013d\u2212e")).isEqualTo("A-B-C-D-E");
    }

    @Test
    void les_ligatures_fi_et_fl_sont_developpees() {
        assertThat(Normalisation.texte("\uFB01not \uFB02ers")).isEqualTo("FINOT FLERS");
    }

    @Test
    void la_virgule_compte_comme_un_espace_puis_les_espaces_sont_reduits() {
        assertThat(Normalisation.texte(" Marie ,  Louise,Anne ")).isEqualTo("MARIE LOUISE ANNE");
    }

    @Test
    void tout_espace_unicode_compte_comme_un_espace() {
        assertThat(Normalisation.texte("Le\u00A0Gall\u202Fdu\tBois\u2003X")).isEqualTo("LE GALL DU BOIS X");
    }

    @Test
    void le_bom_compte_comme_un_espace_comme_dans_valeur_lue() {
        assertThat(Normalisation.texte("\uFEFFLe\uFEFFGall")).isEqualTo("LE GALL");
        assertThat(Normalisation.numeroDocument("AB12\uFEFFCD345")).isEqualTo("AB12CD345");
    }

    @Test
    void le_trait_d_union_et_les_parentheses_restent_significatifs() {
        assertThat(Normalisation.texte("Jean-Pierre")).isEqualTo("JEAN-PIERRE");
        assertThat(Normalisation.texte("Lyon (69)")).isEqualTo("LYON (69)");
    }

    @Test
    void la_normalisation_est_idempotente() {
        String une = Normalisation.texte("  Lœuvre, d’Hélène\u00A0 ");
        assertThat(Normalisation.texte(une)).isEqualTo(une);
    }

    @Test
    void le_numero_est_mis_en_majuscules_sans_aucun_espace_ni_correction_de_caracteres() {
        assertThat(Normalisation.numeroDocument(" ab12\u00A0cd\t345 ")).isEqualTo("AB12CD345");
        assertThat(Normalisation.numeroDocument("AB12CD3O5")).isEqualTo("AB12CD3O5");
    }

    @ParameterizedTest
    @ValueSource(strings = {"14 07 1990", "14.07.1990", "14/07/1990", "14-07-1990", "14071990", "14  07 1990", "14 /07/1990"})
    void une_date_lue_se_lit_jour_mois_annee_avec_ou_sans_separateur(String lue) {
        assertThat(Normalisation.date(lue)).contains(LocalDate.of(1990, 7, 14));
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 02 1990", "14 07 90", "1990 07 14", "14 13 1990", "00 07 1990", "14 juillet 1990", "", "  ",
            "140719900", "14 07 1990 12:00", "14.07-1990", "14/07 1990", "14 / 07 1990"})
    void un_texte_qui_ne_donne_pas_une_date_existante_n_est_pas_interpretable(String lue) {
        assertThat(Normalisation.date(lue)).isEqualTo(Optional.empty());
    }

    @Test
    void une_valeur_nulle_est_refusee() {
        assertThatThrownBy(() -> Normalisation.texte(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Normalisation.numeroDocument(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Normalisation.date(null)).isInstanceOf(NullPointerException.class);
    }
}
