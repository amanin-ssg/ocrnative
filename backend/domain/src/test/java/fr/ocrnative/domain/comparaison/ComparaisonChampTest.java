package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComparaisonChampTest {

    @Test
    void sans_motif_le_champ_est_conforme() {
        assertThat(new ComparaisonChamp(Champ.PRENOMS, "Hélène", Optional.of("HELENE"), Optional.empty()).verdict())
                .isEqualTo(Verdict.CONFORME);
    }

    @ParameterizedTest
    @EnumSource(value = MotifEcart.class, names = {"VALEURS_DIFFERENTES", "DATE_NON_INTERPRETABLE"})
    void avec_un_motif_sur_une_valeur_lue_le_champ_est_en_erreur(MotifEcart motif) {
        assertThat(new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("x"), Optional.of(motif))
                .verdict()).isEqualTo(Verdict.EN_ERREUR);
    }

    @ParameterizedTest
    @EnumSource(value = MotifEcart.class, names = {"NON_LU_ABSENT", "NON_LU_ILLISIBLE"})
    void un_champ_non_lu_n_a_pas_de_valeur_lue(MotifEcart motif) {
        assertThat(new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.empty(), Optional.of(motif)).verdict())
                .isEqualTo(Verdict.EN_ERREUR);
        assertThatThrownBy(() -> new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"),
                Optional.of(motif))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sans_valeur_lue_il_faut_un_motif_de_non_lecture() {
        assertThatThrownBy(() -> new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.empty(), Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.empty(),
                Optional.of(MotifEcart.VALEURS_DIFFERENTES))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void les_valeurs_saisie_et_lue_n_apparaissent_pas_dans_le_toString() {
        String texte = new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPOND"),
                Optional.of(MotifEcart.VALEURS_DIFFERENTES)).toString();

        assertThat(texte).doesNotContainIgnoringCase("dupon").contains("NOM_DE_NAISSANCE", "VALEURS_DIFFERENTES");
    }

    @Test
    void les_champs_sont_obligatoires_et_la_liste_est_figee() {
        assertThatThrownBy(() -> new ComparaisonChamp(null, "Dupont", Optional.of("DUPONT"), Optional.empty()))
                .isInstanceOf(NullPointerException.class);
        ComparaisonChamp champ = new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"), Optional.empty());
        java.util.ArrayList<ComparaisonChamp> source = new java.util.ArrayList<>(List.of(champ));
        ComparaisonIdentite comparaison = new ComparaisonIdentite(source);
        source.clear();
        assertThat(comparaison.champs()).hasSize(1);
    }
}
