package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** US-12.1 (#133) : recevabilité de la décision de l'agent et valeurs retenues. */
class DecisionTest {

    static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    static final LocalDate LE_19_DECEMBRE_2026 = LocalDate.of(2026, 12, 19);
    /** Un mois après le dépôt : les règles de date se jugent quand même à la date de dépôt (E1). */
    static final Instant LE_22_JANVIER_2027 = Instant.parse("2027-01-22T10:00:00Z");

    static final Map<Champ, String> SAISIES = Map.of(
            Champ.NOM_DE_NAISSANCE, "Dupont",
            Champ.PRENOMS, "Marie, Louise",
            Champ.DATE_DE_NAISSANCE, "14/07/1990",
            Champ.LIEU_DE_NAISSANCE, "Lyon (69)",
            Champ.NUMERO_DOCUMENT, "AB12CD345",
            Champ.DATE_EXPIRATION, "03/05/2033");

    /** Le cas « écarts » de la démo : prénoms différents, lieu illisible, numéro différent. */
    static final ComparaisonIdentite ECARTS = new ComparaisonIdentite(List.of(
            new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"), Optional.empty()),
            new ComparaisonChamp(Champ.PRENOMS, "Marie, Louise", Optional.of("MARIE"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 07 1990"), Optional.empty()),
            new ComparaisonChamp(Champ.LIEU_DE_NAISSANCE, "Lyon (69)", Optional.empty(),
                    Optional.of(MotifEcart.NON_LU_ILLISIBLE)),
            new ComparaisonChamp(Champ.NUMERO_DOCUMENT, "AB12CD345", Optional.of("ab12cd845"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_EXPIRATION, "03/05/2033", Optional.of("03 05 2033"), Optional.empty())));

    /**
     * Les 6 champs en écart (#144 : seul un écart se corrige) : nom, naissance et expiration lus différents, en plus
     * des écarts de la démo. Sert aux règles qui portent sur une valeur corrigée ou lue.
     */
    static final ComparaisonIdentite TOUT_EN_ECART = new ComparaisonIdentite(List.of(
            new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPOND"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            ECARTS.champ(Champ.PRENOMS),
            new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 07 1991"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            ECARTS.champ(Champ.LIEU_DE_NAISSANCE),
            ECARTS.champ(Champ.NUMERO_DOCUMENT),
            new ComparaisonChamp(Champ.DATE_EXPIRATION, "03/05/2033", Optional.of("03 05 2034"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES))));

    static DossierADecider lu(ComparaisonIdentite comparaison) {
        return new DossierADecider(NUMERO, StatutDossier.OCR_TERMINE, LE_19_DECEMBRE_2026, SAISIES,
                Optional.of(comparaison));
    }

    static DossierADecider enEchec() {
        return new DossierADecider(NUMERO, StatutDossier.OCR_ECHEC, LE_19_DECEMBRE_2026, SAISIES, Optional.empty());
    }

    static Choix saisie() {
        return new Choix.RetenirSaisie();
    }

    static Choix lecture() {
        return new Choix.RetenirLecture();
    }

    static Choix texte(String correction) {
        return new Choix.Corriger(new Correction.Texte(correction));
    }

    static Choix date(String jour, String mois, String annee) {
        return new Choix.Corriger(new Correction.Date(new SaisieDate(jour, mois, annee)));
    }

    static ResultatDecision decider(DossierADecider dossier, Map<Champ, Choix> choix, boolean atteste) {
        return Decision.decider(dossier, new DecisionAgent(choix, atteste), LE_22_JANVIER_2027);
    }

    static List<ErreurDeSaisie> erreurs(ResultatDecision resultat) {
        assertThat(resultat).isInstanceOf(ResultatDecision.Refusee.class);
        return ((ResultatDecision.Refusee) resultat).erreurs();
    }

    static ResultatDecision.Acceptee acceptee(ResultatDecision resultat) {
        assertThat(resultat).isInstanceOf(ResultatDecision.Acceptee.class);
        return (ResultatDecision.Acceptee) resultat;
    }

    /** Les trois écarts tranchés comme dans le scénario, plus les choix donnés. */
    static Map<Champ, Choix> ecartsTranches(Map<Champ, Choix> enPlus) {
        Map<Champ, Choix> choix = new HashMap<>(Map.of(Champ.PRENOMS, saisie(),
                Champ.LIEU_DE_NAISSANCE, texte("Lyon 3e (69)"), Champ.NUMERO_DOCUMENT, lecture()));
        choix.putAll(enPlus);
        return choix;
    }

    /** Tous les écarts de {@link #TOUT_EN_ECART} tranchés : la démo, plus la saisie pour nom et dates, puis {@code enPlus}. */
    static Map<Champ, Choix> toutTranche(Map<Champ, Choix> enPlus) {
        Map<Champ, Choix> choix = ecartsTranches(Map.of(Champ.NOM_DE_NAISSANCE, saisie(),
                Champ.DATE_DE_NAISSANCE, saisie(), Champ.DATE_EXPIRATION, saisie()));
        choix.putAll(enPlus);
        return choix;
    }

    @Test
    void des_ecarts_tranches_valident_le_dossier_avec_l_origine_de_chaque_valeur() {
        ResultatDecision.Acceptee validation = acceptee(decider(lu(ECARTS), ecartsTranches(Map.of()), false));

        assertThat(validation.numero()).isEqualTo(NUMERO);
        assertThat(validation.valideLe()).isEqualTo(LE_22_JANVIER_2027);
        assertThat(validation.valeurs())
                .extracting(ValeurRetenue::champ, ValeurRetenue::origine, ValeurRetenue::valeur,
                        ValeurRetenue::correctionBrute)
                .containsExactly(
                        tuple(Champ.NOM_DE_NAISSANCE, OrigineValeur.SAISIE, "Dupont", Optional.empty()),
                        tuple(Champ.PRENOMS, OrigineValeur.SAISIE, "Marie, Louise", Optional.empty()),
                        tuple(Champ.DATE_DE_NAISSANCE, OrigineValeur.SAISIE, "14/07/1990", Optional.empty()),
                        tuple(Champ.LIEU_DE_NAISSANCE, OrigineValeur.CORRECTION, "Lyon 3e (69)", Optional.of("Lyon 3e (69)")),
                        // la lecture retenue est normalisée comme une saisie
                        tuple(Champ.NUMERO_DOCUMENT, OrigineValeur.LECTURE, "AB12CD845", Optional.empty()),
                        tuple(Champ.DATE_EXPIRATION, OrigineValeur.SAISIE, "03/05/2033", Optional.empty()));
    }

    @Test
    void une_correction_est_normalisee_et_sa_saisie_brute_est_gardee() {
        ResultatDecision.Acceptee validation = acceptee(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(
                Champ.LIEU_DE_NAISSANCE, texte("  Lyon   3e (69) "),
                Champ.DATE_EXPIRATION, date("3", "5", "2033"))), false));

        assertThat(validation.valeurs().get(3).valeur()).isEqualTo("Lyon 3e (69)");
        assertThat(validation.valeurs().get(3).correctionBrute()).contains("  Lyon   3e (69) ");
        assertThat(validation.valeurs().get(5)).isEqualTo(new ValeurRetenue(Champ.DATE_EXPIRATION,
                OrigineValeur.CORRECTION, "03/05/2033", Optional.of("3/5/2033")));
    }

    @Test
    void une_date_lue_retenue_est_relue_au_format_jj_mm_aaaa() {
        ResultatDecision.Acceptee validation = acceptee(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(
                Champ.DATE_DE_NAISSANCE, lecture())), false));

        assertThat(validation.valeurs().get(2)).isEqualTo(
                new ValeurRetenue(Champ.DATE_DE_NAISSANCE, OrigineValeur.LECTURE, "14/07/1991", Optional.empty()));
    }

    @Test
    void un_ecart_non_tranche_est_refuse_avec_CHOIX_OBLIGATOIRE() {
        Map<Champ, Choix> choix = ecartsTranches(Map.of());
        choix.remove(Champ.PRENOMS);

        assertThat(erreurs(decider(lu(ECARTS), choix, false)))
                .containsExactly(new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.CHOIX_OBLIGATOIRE));
    }

    /** #144 : un champ conforme retient la saisie, sans action de l'agent (D1) ; seul un choix SAISIE y est toléré. */
    @Test
    void sur_un_champ_conforme_une_correction_ou_une_lecture_est_refusee_avec_CHOIX_INATTENDU() {
        assertThat(erreurs(decider(lu(ECARTS), ecartsTranches(Map.of(Champ.NOM_DE_NAISSANCE, texte("Durand"))), false)))
                .containsExactly(new ErreurDeSaisie(Champ.NOM_DE_NAISSANCE, CodeErreur.CHOIX_INATTENDU));
        assertThat(erreurs(decider(lu(ECARTS), ecartsTranches(Map.of(Champ.DATE_EXPIRATION, lecture(),
                Champ.DATE_DE_NAISSANCE, date("14", "07", "1990"))), false)))
                .containsExactly(new ErreurDeSaisie(Champ.DATE_DE_NAISSANCE, CodeErreur.CHOIX_INATTENDU),
                        new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.CHOIX_INATTENDU));
    }

    /**
     * Comparaison où l'expiration saisie {@code expiration} (jj/mm/aaaa) a été lue à l'identique (CONFORME), les autres
     * champs comme dans la démo « écarts ».
     */
    static DossierADecider expirationConforme(String expiration) {
        Map<Champ, String> saisies = new HashMap<>(SAISIES);
        saisies.put(Champ.DATE_EXPIRATION, expiration);
        ComparaisonIdentite comparaison = new ComparaisonIdentite(ECARTS.champs().stream()
                .map(champ -> champ.champ() == Champ.DATE_EXPIRATION
                        ? new ComparaisonChamp(Champ.DATE_EXPIRATION, expiration,
                        Optional.of(expiration.replace('/', ' ')), Optional.empty())
                        : champ).toList());
        return new DossierADecider(NUMERO, StatutDossier.OCR_TERMINE, LE_19_DECEMBRE_2026, saisies,
                Optional.of(comparaison));
    }

    /** #144, BO cas 2 : une saisie conforme refusée par les règles à la date de dépôt se corrige. */
    @Test
    void un_champ_conforme_dont_la_saisie_est_refusee_au_depot_se_corrige() {
        // déposé le 19/12/2026 : une expiration au 20/12/2036 dépasse les 10 ans
        DossierADecider tropLointaine = expirationConforme("20/12/2036");
        assertThat(erreurs(decider(tropLointaine, ecartsTranches(Map.of()), false)))
                .containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.EXPIRATION_TROP_LOINTAINE));

        ResultatDecision.Acceptee validation = acceptee(decider(tropLointaine, ecartsTranches(Map.of(
                Champ.DATE_EXPIRATION, date("19", "12", "2036"))), false));

        assertThat(validation.valeurs().getLast()).isEqualTo(new ValeurRetenue(Champ.DATE_EXPIRATION,
                OrigineValeur.CORRECTION, "19/12/2036", Optional.of("19/12/2036")));
        // une lecture n'est jamais une correction : elle reste inattendue
        assertThat(erreurs(decider(tropLointaine, ecartsTranches(Map.of(Champ.DATE_EXPIRATION, lecture())), false)))
                .containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.CHOIX_INATTENDU));
        // seul le champ refusé s'ouvre : corriger le nom, conforme et valide, reste inattendu
        assertThat(erreurs(decider(tropLointaine, ecartsTranches(Map.of(Champ.DATE_EXPIRATION, date("19", "12", "2036"),
                Champ.NOM_DE_NAISSANCE, texte("Durand"))), false)))
                .containsExactly(new ErreurDeSaisie(Champ.NOM_DE_NAISSANCE, CodeErreur.CHOIX_INATTENDU));
    }

    /** #144, BO cas 3 : une carte expirée au dépôt ne se rattrape pas par une correction. */
    @Test
    void une_carte_expiree_au_depot_reste_refusee_avec_DOCUMENT_EXPIRE_meme_corrigee() {
        DossierADecider expiree = expirationConforme("18/12/2026");

        assertThat(erreurs(decider(expiree, ecartsTranches(Map.of(Champ.DATE_EXPIRATION, date("03", "05", "2033"))),
                false))).containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.DOCUMENT_EXPIRE));
        assertThat(erreurs(decider(expiree, ecartsTranches(Map.of(Champ.NOM_DE_NAISSANCE, texte("Durand"))), false)))
                .containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.DOCUMENT_EXPIRE));
    }

    @Test
    void sur_un_champ_conforme_un_choix_SAISIE_est_tolere() {
        ResultatDecision.Acceptee validation = acceptee(decider(lu(ECARTS),
                ecartsTranches(Map.of(Champ.NOM_DE_NAISSANCE, saisie())), false));

        assertThat(validation.valeurs().getFirst())
                .isEqualTo(new ValeurRetenue(Champ.NOM_DE_NAISSANCE, OrigineValeur.SAISIE, "Dupont", Optional.empty()));
    }

    @Test
    void une_correction_suit_les_regles_de_la_saisie() {
        assertThat(erreurs(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.DATE_EXPIRATION, date("31", "02", "2030"))),
                false))).containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.DATE_INEXISTANTE));
        assertThat(erreurs(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.LIEU_DE_NAISSANCE, texte(" "))), false)))
                .containsExactly(new ErreurDeSaisie(Champ.LIEU_DE_NAISSANCE, CodeErreur.OBLIGATOIRE));
    }

    @ParameterizedTest(name = "expiration corrigée au {0} : {1}")
    @CsvSource({
            "20/12/2026, ''",
            "19/12/2026, ''",
            "18/12/2026, DOCUMENT_EXPIRE",
            "19/12/2036, ''",
            "20/12/2036, EXPIRATION_TROP_LOINTAINE"})
    void les_regles_de_date_se_jugent_a_la_date_de_depot(String expiration, String code) {
        String[] parties = expiration.split("/");

        ResultatDecision resultat = decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.DATE_EXPIRATION,
                date(parties[0], parties[1], parties[2]))), false);

        if (code.isEmpty()) {
            assertThat(resultat).isInstanceOf(ResultatDecision.Acceptee.class);
        } else {
            assertThat(erreurs(resultat)).containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.valueOf(code)));
        }
    }

    /**
     * Comme pour la saisie, un champ porte la première règle qu'il ne respecte pas : une expiration corrigée au
     * 01/01/1990 est d'abord expirée à la date de dépôt. Comme la naissance retenue est avant le dépôt et l'expiration
     * au plus tôt le jour du dépôt, EXPIRATION_AVANT_NAISSANCE n'apparaît qu'avec une naissance elle-même refusée.
     */
    @Test
    void les_regles_croisees_s_appliquent_aux_valeurs_retenues() {
        assertThat(erreurs(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.DATE_EXPIRATION, date("01", "01", "1990"))),
                false))).containsExactly(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.DOCUMENT_EXPIRE));
        // une naissance corrigée est comparée à l'expiration retenue (la saisie, ici 03/05/2033)
        assertThat(erreurs(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.DATE_DE_NAISSANCE, date("04", "05", "2033"))),
                false))).containsExactly(
                new ErreurDeSaisie(Champ.DATE_DE_NAISSANCE, CodeErreur.DATE_NAISSANCE_FUTURE),
                new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.EXPIRATION_AVANT_NAISSANCE));
        // une expiration lue (03/05/2034) est comparée à la naissance corrigée
        assertThat(erreurs(decider(lu(TOUT_EN_ECART), toutTranche(Map.of(Champ.DATE_DE_NAISSANCE, date("04", "05", "2034"),
                Champ.DATE_EXPIRATION, lecture())), false)))
                .contains(new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.EXPIRATION_AVANT_NAISSANCE));
    }

    @Test
    void la_lecture_d_un_champ_non_lu_ne_peut_pas_etre_retenue() {
        assertThat(erreurs(decider(lu(ECARTS), ecartsTranches(Map.of(Champ.LIEU_DE_NAISSANCE, lecture())), false)))
                .containsExactly(new ErreurDeSaisie(Champ.LIEU_DE_NAISSANCE, CodeErreur.LECTURE_INDISPONIBLE));
    }

    @Test
    void une_lecture_retenue_doit_respecter_les_regles_de_la_saisie() {
        ComparaisonIdentite dateIlleLisible = new ComparaisonIdentite(ECARTS.champs().stream()
                .map(champ -> champ.champ() == Champ.DATE_DE_NAISSANCE
                        ? new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 O7 1990"),
                        Optional.of(MotifEcart.DATE_NON_INTERPRETABLE))
                        : champ)
                .toList());

        assertThat(erreurs(decider(lu(dateIlleLisible), ecartsTranches(Map.of(Champ.DATE_DE_NAISSANCE, lecture())),
                false))).containsExactly(new ErreurDeSaisie(Champ.DATE_DE_NAISSANCE, CodeErreur.DATE_MAL_FORMEE));
    }

    @Test
    void les_erreurs_viennent_toutes_dans_l_ordre_du_formulaire() {
        Map<Champ, Choix> choix = new HashMap<>(Map.of(Champ.DATE_EXPIRATION, date("31", "02", "2030"),
                Champ.LIEU_DE_NAISSANCE, lecture(), Champ.NUMERO_DOCUMENT, texte("12")));

        assertThat(erreurs(decider(lu(ECARTS), choix, false))).containsExactly(
                new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.CHOIX_OBLIGATOIRE),
                new ErreurDeSaisie(Champ.LIEU_DE_NAISSANCE, CodeErreur.LECTURE_INDISPONIBLE),
                new ErreurDeSaisie(Champ.NUMERO_DOCUMENT, CodeErreur.FORMAT_NUMERO_DOCUMENT),
                // l'expiration est conforme : la corriger est refusé (#144), avant même ses règles de date
                new ErreurDeSaisie(Champ.DATE_EXPIRATION, CodeErreur.CHOIX_INATTENDU));
    }

    @Test
    void apres_un_echec_la_saisie_est_retenue_si_le_controle_manuel_est_atteste() {
        ResultatDecision.Acceptee validation = acceptee(decider(enEchec(),
                Map.of(Champ.DATE_EXPIRATION, date("3", "05", "2034")), true));

        assertThat(validation.valeurs()).extracting(ValeurRetenue::origine).containsExactly(OrigineValeur.SAISIE,
                OrigineValeur.SAISIE, OrigineValeur.SAISIE, OrigineValeur.SAISIE, OrigineValeur.SAISIE,
                OrigineValeur.CORRECTION);
        assertThat(validation.valeurs()).extracting(ValeurRetenue::valeur).containsExactly("Dupont", "Marie, Louise",
                "14/07/1990", "Lyon (69)", "AB12CD345", "03/05/2034");
    }

    @Test
    void apres_un_echec_le_controle_manuel_doit_etre_atteste() {
        assertThat(erreurs(decider(enEchec(), Map.of(), false)))
                .containsExactly(new ErreurDeSaisie(Champ.CONTROLE_MANUEL, CodeErreur.CONTROLE_MANUEL_OBLIGATOIRE));
        assertThat(erreurs(decider(enEchec(), Map.of(Champ.PRENOMS, texte("")), false))).containsExactly(
                new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.OBLIGATOIRE),
                new ErreurDeSaisie(Champ.CONTROLE_MANUEL, CodeErreur.CONTROLE_MANUEL_OBLIGATOIRE));
    }

    @Test
    void apres_un_echec_aucune_lecture_ne_peut_etre_retenue() {
        assertThat(erreurs(decider(enEchec(), Map.of(Champ.NOM_DE_NAISSANCE, lecture()), true)))
                .containsExactly(new ErreurDeSaisie(Champ.NOM_DE_NAISSANCE, CodeErreur.LECTURE_INDISPONIBLE));
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = {"SOUMIS", "OCR_EN_COURS"})
    void un_dossier_pas_encore_lu_n_est_pas_validable(StatutDossier statut) {
        DossierADecider dossier = new DossierADecider(NUMERO, statut, LE_19_DECEMBRE_2026, SAISIES, Optional.empty());

        assertThat(decider(dossier, Map.of(), true))
                .isEqualTo(new ResultatDecision.NonValidable(CodeErreur.DOSSIER_NON_VALIDABLE));
    }

    @Test
    void un_dossier_lu_pas_encore_compare_n_est_pas_validable() {
        DossierADecider dossier = new DossierADecider(NUMERO, StatutDossier.OCR_TERMINE, LE_19_DECEMBRE_2026, SAISIES,
                Optional.empty());

        assertThat(decider(dossier, ecartsTranches(Map.of()), true))
                .isEqualTo(new ResultatDecision.NonValidable(CodeErreur.DOSSIER_NON_VALIDABLE));
    }

    @Test
    void un_dossier_deja_valide_le_reste() {
        DossierADecider dossier = new DossierADecider(NUMERO, StatutDossier.VALIDE, LE_19_DECEMBRE_2026, SAISIES,
                Optional.of(ECARTS));

        assertThat(decider(dossier, ecartsTranches(Map.of()), false))
                .isEqualTo(new ResultatDecision.NonValidable(CodeErreur.DOSSIER_DEJA_VALIDE));
    }

    @Test
    void la_comparaison_figee_n_est_pas_modifiee() {
        ComparaisonIdentite avant = new ComparaisonIdentite(ECARTS.champs());

        decider(lu(ECARTS), ecartsTranches(Map.of()), false);

        assertThat(ECARTS).isEqualTo(avant);
    }
}
