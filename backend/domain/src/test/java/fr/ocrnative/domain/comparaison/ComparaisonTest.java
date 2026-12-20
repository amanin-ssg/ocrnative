package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static fr.ocrnative.domain.comparaison.MotifEcart.DATE_NON_INTERPRETABLE;
import static fr.ocrnative.domain.comparaison.MotifEcart.NON_LU_ABSENT;
import static fr.ocrnative.domain.comparaison.MotifEcart.NON_LU_ILLISIBLE;
import static fr.ocrnative.domain.comparaison.MotifEcart.VALEURS_DIFFERENTES;
import static fr.ocrnative.domain.comparaison.Verdict.CONFORME;
import static fr.ocrnative.domain.comparaison.Verdict.EN_ERREUR;
import static fr.ocrnative.domain.ocr.ValeurLue.absente;
import static fr.ocrnative.domain.ocr.ValeurLue.illisible;
import static fr.ocrnative.domain.ocr.ValeurLue.lue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/** US-9.2 (#93) : comparaison champ par champ, sur les deux cas de démo du README. */
class ComparaisonTest {

    private static final Horloge LE_20_DECEMBRE_2026 = () -> Instant.parse("2026-12-20T12:00:00Z");

    /** Lecture du cas « conforme » de la démo (fixture conforme.json du faux fournisseur). */
    private static final ChampsLus LECTURE_CONFORME = new ChampsLus(lue("DUPONT"), lue("HELENE, LOUISE"),
            lue("14 07 1990"), lue("LYON (69)"), lue("AB12CD345"), lue("03 05 2033"));

    /** Lecture du cas « écarts » de la démo (fixture ecarts.json du faux fournisseur). */
    private static final ChampsLus LECTURE_ECARTS = new ChampsLus(lue("DUPONT"), lue("MARIE"),
            lue("14 07 1990"), illisible(), lue("AB12CD845"), lue("03 05 2033"));

    private static IdentiteDeclaree identite(String nomDUsage, String prenoms) {
        ResultatValidation resultat = IdentiteDeclaree.valider(new SaisieIdentite("Dupont", nomDUsage, prenoms,
                new SaisieDate("14", "07", "1990"), "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033")),
                LE_20_DECEMBRE_2026);
        return ((ResultatValidation.Valide) resultat).identite();
    }

    private static IdentiteDeclaree saisieDeDemo() {
        return identite(null, "Hélène, Louise");
    }

    private static ChampsLus conformeSauf(Champ champ, ValeurLue valeur) {
        return new ChampsLus(
                champ == Champ.NOM_DE_NAISSANCE ? valeur : LECTURE_CONFORME.nomDeNaissance(),
                champ == Champ.PRENOMS ? valeur : LECTURE_CONFORME.prenoms(),
                champ == Champ.DATE_DE_NAISSANCE ? valeur : LECTURE_CONFORME.dateDeNaissance(),
                champ == Champ.LIEU_DE_NAISSANCE ? valeur : LECTURE_CONFORME.lieuDeNaissance(),
                champ == Champ.NUMERO_DOCUMENT ? valeur : LECTURE_CONFORME.numeroDocument(),
                champ == Champ.DATE_EXPIRATION ? valeur : LECTURE_CONFORME.dateExpiration());
    }

    @Test
    void cas_conforme_de_la_demo_les_6_champs_sont_conformes() {
        ComparaisonIdentite comparaison = Comparaison.de(saisieDeDemo(), LECTURE_CONFORME);

        assertThat(comparaison.champs()).extracting(ComparaisonChamp::champ, ComparaisonChamp::verdict)
                .containsExactly(
                        tuple(Champ.NOM_DE_NAISSANCE, CONFORME),
                        tuple(Champ.PRENOMS, CONFORME),
                        tuple(Champ.DATE_DE_NAISSANCE, CONFORME),
                        tuple(Champ.LIEU_DE_NAISSANCE, CONFORME),
                        tuple(Champ.NUMERO_DOCUMENT, CONFORME),
                        tuple(Champ.DATE_EXPIRATION, CONFORME));
        assertThat(comparaison.nombreDErreurs()).isZero();
        assertThat(comparaison.toutEstConforme()).isTrue();
    }

    @Test
    void cas_avec_ecarts_de_la_demo_3_champs_sont_en_erreur() {
        ComparaisonIdentite comparaison = Comparaison.de(identite(null, "Marie, Louise"), LECTURE_ECARTS);

        assertThat(comparaison.champs()).extracting(ComparaisonChamp::champ, ComparaisonChamp::verdict, ComparaisonChamp::motif)
                .containsExactly(
                        tuple(Champ.NOM_DE_NAISSANCE, CONFORME, Optional.empty()),
                        tuple(Champ.PRENOMS, EN_ERREUR, Optional.of(VALEURS_DIFFERENTES)),
                        tuple(Champ.DATE_DE_NAISSANCE, CONFORME, Optional.empty()),
                        tuple(Champ.LIEU_DE_NAISSANCE, EN_ERREUR, Optional.of(NON_LU_ILLISIBLE)),
                        tuple(Champ.NUMERO_DOCUMENT, EN_ERREUR, Optional.of(VALEURS_DIFFERENTES)),
                        tuple(Champ.DATE_EXPIRATION, CONFORME, Optional.empty()));
        assertThat(comparaison.nombreDErreurs()).isEqualTo(3);
        assertThat(comparaison.toutEstConforme()).isFalse();
    }

    @Test
    void chaque_champ_porte_la_valeur_saisie_telle_qu_affichee_et_le_texte_brut_lu() {
        ComparaisonIdentite comparaison = Comparaison.de(saisieDeDemo(), LECTURE_CONFORME);

        assertThat(comparaison.champs()).extracting(ComparaisonChamp::saisie, ComparaisonChamp::lue)
                .containsExactly(
                        tuple("Dupont", Optional.of("DUPONT")),
                        tuple("Hélène, Louise", Optional.of("HELENE, LOUISE")),
                        tuple("14/07/1990", Optional.of("14 07 1990")),
                        tuple("Lyon (69)", Optional.of("LYON (69)")),
                        tuple("AB12CD345", Optional.of("AB12CD345")),
                        tuple("03/05/2033", Optional.of("03 05 2033")));
    }

    @Test
    void un_champ_absent_de_la_lecture_est_en_erreur_sans_valeur_lue() {
        ComparaisonChamp expiration = Comparaison.de(saisieDeDemo(), conformeSauf(Champ.DATE_EXPIRATION, absente()))
                .champ(Champ.DATE_EXPIRATION);

        assertThat(expiration.verdict()).isEqualTo(EN_ERREUR);
        assertThat(expiration.motif()).contains(NON_LU_ABSENT);
        assertThat(expiration.lue()).isEmpty();
        assertThat(expiration.saisie()).isEqualTo("03/05/2033");
    }

    @Test
    void un_champ_illisible_est_en_erreur_sans_valeur_lue() {
        ComparaisonChamp nom = Comparaison.de(saisieDeDemo(), conformeSauf(Champ.NOM_DE_NAISSANCE, illisible()))
                .champ(Champ.NOM_DE_NAISSANCE);

        assertThat(nom.motif()).contains(NON_LU_ILLISIBLE);
        assertThat(nom.lue()).isEmpty();
    }

    @Test
    void une_date_lue_non_interpretable_est_en_erreur_avec_le_texte_lu() {
        ComparaisonChamp naissance = Comparaison.de(saisieDeDemo(),
                conformeSauf(Champ.DATE_DE_NAISSANCE, lue("31 02 1990"))).champ(Champ.DATE_DE_NAISSANCE);

        assertThat(naissance.verdict()).isEqualTo(EN_ERREUR);
        assertThat(naissance.motif()).contains(DATE_NON_INTERPRETABLE);
        assertThat(naissance.lue()).contains("31 02 1990");
    }

    @Test
    void une_date_lue_differente_est_en_erreur_pour_valeurs_differentes() {
        ComparaisonChamp expiration = Comparaison.de(saisieDeDemo(),
                conformeSauf(Champ.DATE_EXPIRATION, lue("03 05 2034"))).champ(Champ.DATE_EXPIRATION);

        assertThat(expiration.motif()).contains(VALEURS_DIFFERENTES);
    }

    @Test
    void le_nom_et_le_lieu_sont_compares_apres_normalisation() {
        ComparaisonIdentite comparaison = Comparaison.de(saisieDeDemo(),
                conformeSauf(Champ.LIEU_DE_NAISSANCE, lue("LYON\u00A0(69)")));

        assertThat(comparaison.champ(Champ.LIEU_DE_NAISSANCE).verdict()).isEqualTo(CONFORME);
        assertThat(Comparaison.de(saisieDeDemo(), conformeSauf(Champ.NOM_DE_NAISSANCE, lue("DUPOND")))
                .champ(Champ.NOM_DE_NAISSANCE).motif()).contains(VALEURS_DIFFERENTES);
    }

    @Test
    void le_numero_est_compare_sans_espaces() {
        assertThat(Comparaison.de(saisieDeDemo(), conformeSauf(Champ.NUMERO_DOCUMENT, lue("AB12 CD345")))
                .champ(Champ.NUMERO_DOCUMENT).verdict()).isEqualTo(CONFORME);
    }

    @Test
    void le_nom_d_usage_n_est_pas_compare() {
        ComparaisonIdentite comparaison = Comparaison.de(identite("Martin", "Hélène, Louise"), LECTURE_CONFORME);

        assertThat(comparaison.champs()).hasSize(6)
                .extracting(ComparaisonChamp::champ).doesNotContain(Champ.NOM_D_USAGE);
        assertThat(comparaison.toutEstConforme()).isTrue();
    }

    @Test
    void un_champ_non_compare_est_refuse() {
        ComparaisonIdentite comparaison = Comparaison.de(saisieDeDemo(), LECTURE_CONFORME);

        assertThatThrownBy(() -> comparaison.champ(Champ.NOM_D_USAGE)).isInstanceOf(IllegalArgumentException.class);
    }
}
