package fr.ocrnative.application.port.in;

import fr.ocrnative.application.port.in.DetailDossier.ChampSaisi;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-11.1 (#114) : invariants du détail d'un dossier lu par l'agent. */
class DetailDossierTest {

    static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    static final LocalDate LE_19_DECEMBRE = LocalDate.of(2026, 12, 19);

    static final List<ChampSaisi> SAISIES = List.of(
            new ChampSaisi(Champ.NOM_DE_NAISSANCE, "Dupont"),
            new ChampSaisi(Champ.PRENOMS, "Marie, Louise"),
            new ChampSaisi(Champ.DATE_DE_NAISSANCE, "14/07/1990"),
            new ChampSaisi(Champ.LIEU_DE_NAISSANCE, "Lyon (69)"),
            new ChampSaisi(Champ.NUMERO_DOCUMENT, "AB12CD345"),
            new ChampSaisi(Champ.DATE_EXPIRATION, "03/05/2033"));

    static final ComparaisonIdentite TROIS_ECARTS = new ComparaisonIdentite(List.of(
            new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"), Optional.empty()),
            new ComparaisonChamp(Champ.PRENOMS, "Marie, Louise", Optional.of("MARIE"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 07 1990"), Optional.empty()),
            new ComparaisonChamp(Champ.LIEU_DE_NAISSANCE, "Lyon (69)", Optional.empty(),
                    Optional.of(MotifEcart.NON_LU_ILLISIBLE)),
            new ComparaisonChamp(Champ.NUMERO_DOCUMENT, "AB12CD345", Optional.of("AB12CD845"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_EXPIRATION, "03/05/2033", Optional.of("03 05 2033"), Optional.empty())));

    static DetailDossier compare(ComparaisonIdentite comparaison) {
        return new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.OCR_TERMINE, Optional.empty(), TypeDocument.PNG,
                Optional.of("Martin"), SAISIES, Optional.of(comparaison));
    }

    static DetailDossier sansComparaison(StatutDossier statut, Optional<CauseEchecOcr> cause) {
        return new DetailDossier(NUMERO, LE_19_DECEMBRE, statut, cause, TypeDocument.PDF, Optional.empty(), SAISIES,
                Optional.empty());
    }

    @Test
    void un_dossier_compare_donne_son_nombre_de_champs_en_erreur() {
        assertThat(compare(TROIS_ECARTS).champsEnErreur()).contains(3);
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = {"SOUMIS", "OCR_EN_COURS", "OCR_TERMINE"})
    void sans_comparaison_le_nombre_de_champs_en_erreur_est_inconnu(StatutDossier statut) {
        assertThat(sansComparaison(statut, Optional.empty()).champsEnErreur()).isEmpty();
    }

    @Test
    void un_dossier_en_echec_a_sa_cause_et_pas_de_comparaison() {
        DetailDossier echec = sansComparaison(StatutDossier.OCR_ECHEC, Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU));

        assertThat(echec.causeEchec()).contains(CauseEchecOcr.DOCUMENT_NON_RECONNU);
        assertThat(echec.comparaison()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = {"SOUMIS", "OCR_EN_COURS", "OCR_ECHEC"})
    void seul_un_dossier_lu_ou_valide_peut_avoir_une_comparaison(StatutDossier statut) {
        Optional<CauseEchecOcr> cause = statut == StatutDossier.OCR_ECHEC
                ? Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU) : Optional.empty();

        assertThatIllegalArgumentException().isThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE, statut, cause,
                TypeDocument.PNG, Optional.empty(), SAISIES, Optional.of(TROIS_ECARTS)));
    }

    @Test
    void la_cause_accompagne_un_dossier_en_echec_et_lui_seul() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> sansComparaison(StatutDossier.OCR_ECHEC, Optional.empty()));
        assertThatIllegalArgumentException().isThrownBy(
                () -> sansComparaison(StatutDossier.SOUMIS, Optional.of(CauseEchecOcr.DELAI_DEPASSE)));
    }

    static final DetailDossier.Validation VALIDATION = new DetailDossier.Validation(
            Instant.parse("2026-12-22T13:05:00Z"), List.of(
            new ValeurRetenue(Champ.NOM_DE_NAISSANCE, OrigineValeur.SAISIE, "Dupont", Optional.empty()),
            new ValeurRetenue(Champ.PRENOMS, OrigineValeur.SAISIE, "Marie, Louise", Optional.empty()),
            new ValeurRetenue(Champ.DATE_DE_NAISSANCE, OrigineValeur.SAISIE, "14/07/1990", Optional.empty()),
            new ValeurRetenue(Champ.LIEU_DE_NAISSANCE, OrigineValeur.CORRECTION, "Lyon 3e (69)",
                    Optional.of("Lyon 3e (69)")),
            new ValeurRetenue(Champ.NUMERO_DOCUMENT, OrigineValeur.LECTURE, "AB12CD845", Optional.empty()),
            new ValeurRetenue(Champ.DATE_EXPIRATION, OrigineValeur.SAISIE, "03/05/2033", Optional.empty())));

    static DetailDossier valide(Optional<CauseEchecOcr> cause, Optional<ComparaisonIdentite> comparaison,
                                Optional<DetailDossier.Validation> validation) {
        return new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.VALIDE, cause, TypeDocument.PNG,
                Optional.empty(), SAISIES, comparaison, validation);
    }

    @Test
    void un_dossier_valide_apres_lecture_garde_sa_comparaison_et_son_nombre_de_champs_en_erreur() {
        DetailDossier detail = valide(Optional.empty(), Optional.of(TROIS_ECARTS), Optional.of(VALIDATION));

        assertThat(detail.champsEnErreur()).contains(3);
        assertThat(detail.validation()).contains(VALIDATION);
    }

    @Test
    void un_dossier_valide_apres_echec_garde_sa_cause() {
        assertThat(valide(Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU), Optional.empty(), Optional.of(VALIDATION))
                .causeEchec()).contains(CauseEchecOcr.DOCUMENT_NON_RECONNU);
    }

    @Test
    void un_dossier_valide_a_sa_comparaison_ou_sa_cause_l_une_ou_l_autre() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> valide(Optional.empty(), Optional.empty(), Optional.of(VALIDATION)));
        assertThatIllegalArgumentException().isThrownBy(() -> valide(Optional.of(CauseEchecOcr.DELAI_DEPASSE),
                Optional.of(TROIS_ECARTS), Optional.of(VALIDATION)));
    }

    @Test
    void la_validation_accompagne_un_dossier_valide_et_lui_seul() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> valide(Optional.empty(), Optional.of(TROIS_ECARTS), Optional.empty()));
        assertThatIllegalArgumentException().isThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE,
                StatutDossier.OCR_TERMINE, Optional.empty(), TypeDocument.PNG, Optional.empty(), SAISIES,
                Optional.of(TROIS_ECARTS), Optional.of(VALIDATION)));
    }

    @Test
    void les_valeurs_retenues_sont_les_6_champs_compares_dans_l_ordre_du_formulaire() {
        List<ValeurRetenue> inversees = new ArrayList<>(VALIDATION.valeurs());
        java.util.Collections.swap(inversees, 0, 1);

        assertThatIllegalArgumentException().isThrownBy(
                () -> new DetailDossier.Validation(VALIDATION.valideLe(), inversees));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new DetailDossier.Validation(VALIDATION.valideLe(), VALIDATION.valeurs().subList(0, 5)));
    }

    @Test
    void la_representation_texte_d_un_dossier_valide_ne_montre_aucune_valeur() {
        assertThat(valide(Optional.empty(), Optional.of(TROIS_ECARTS), Optional.of(VALIDATION)).toString())
                .contains("VALIDE").doesNotContain("Lyon", "AB12CD", "Dupont", "Marie");
    }

    @Test
    void les_saisies_sont_les_6_champs_compares_dans_l_ordre_du_formulaire() {
        List<ChampSaisi> inversees = new ArrayList<>(SAISIES);
        java.util.Collections.swap(inversees, 0, 1);
        List<ChampSaisi> avecNomDUsage = new ArrayList<>(SAISIES);
        avecNomDUsage.add(new ChampSaisi(Champ.NOM_D_USAGE, "Martin"));

        for (List<ChampSaisi> saisies : List.of(inversees, avecNomDUsage, SAISIES.subList(0, 5))) {
            assertThatIllegalArgumentException().isThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE,
                    StatutDossier.SOUMIS, Optional.empty(), TypeDocument.PNG, Optional.empty(), saisies,
                    Optional.empty()));
        }
    }

    @Test
    void les_saisies_ne_changent_plus_apres_la_construction() {
        List<ChampSaisi> saisies = new ArrayList<>(SAISIES);
        DetailDossier detail = new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                TypeDocument.PNG, Optional.empty(), saisies, Optional.empty());

        saisies.clear();

        assertThat(detail.saisies()).hasSize(6);
        assertThatThrownBy(() -> detail.saisies().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aucune_valeur_n_est_nulle() {
        assertThatThrownBy(() -> new DetailDossier(null, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                TypeDocument.PNG, Optional.empty(), SAISIES, Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                null, Optional.empty(), SAISIES, Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                TypeDocument.PNG, null, SAISIES, Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DetailDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                TypeDocument.PNG, Optional.empty(), SAISIES, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ChampSaisi(Champ.PRENOMS, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void la_representation_texte_ne_montre_aucune_valeur_d_identite() {
        String texte = compare(TROIS_ECARTS).toString();

        assertThat(texte).contains("OCR-2026-000003", "OCR_TERMINE")
                .doesNotContain("Dupont", "DUPONT", "Marie", "MARIE", "Martin", "Lyon", "AB12CD", "1990", "2033");
    }
}
