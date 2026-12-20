package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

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
    void les_champs_sont_obligatoires() {
        assertThatThrownBy(() -> new ComparaisonChamp(null, "Dupont", Optional.of("DUPONT"), Optional.empty()))
                .isInstanceOf(NullPointerException.class);
    }

    private static List<ComparaisonChamp> sixChamps() {
        return Stream.of(Champ.NOM_DE_NAISSANCE, Champ.PRENOMS, Champ.DATE_DE_NAISSANCE, Champ.LIEU_DE_NAISSANCE,
                        Champ.NUMERO_DOCUMENT, Champ.DATE_EXPIRATION)
                .map(champ -> new ComparaisonChamp(champ, "x", Optional.of("X"), Optional.empty()))
                .toList();
    }

    @Test
    void une_comparaison_porte_les_6_champs_compares_dans_l_ordre_du_formulaire() {
        assertThat(new ComparaisonIdentite(sixChamps()).champs()).hasSize(6);

        List<ComparaisonChamp> desordre = new ArrayList<>(sixChamps());
        Collections.swap(desordre, 0, 1);
        assertThatThrownBy(() -> new ComparaisonIdentite(desordre)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ComparaisonIdentite(sixChamps().subList(0, 5)))
                .isInstanceOf(IllegalArgumentException.class);
        List<ComparaisonChamp> avecNomDUsage = new ArrayList<>(sixChamps());
        avecNomDUsage.set(0, new ComparaisonChamp(Champ.NOM_D_USAGE, "x", Optional.of("X"), Optional.empty()));
        assertThatThrownBy(() -> new ComparaisonIdentite(avecNomDUsage)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void la_liste_des_champs_est_figee() {
        List<ComparaisonChamp> source = new ArrayList<>(sixChamps());
        ComparaisonIdentite comparaison = new ComparaisonIdentite(source);
        source.set(0, source.get(1));

        assertThat(comparaison.champs().getFirst().champ()).isEqualTo(Champ.NOM_DE_NAISSANCE);
    }
}
