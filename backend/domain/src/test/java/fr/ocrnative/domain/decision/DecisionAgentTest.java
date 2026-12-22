package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-12.1 (#133) : invariants des données de la décision. */
class DecisionAgentTest {

    @Test
    void seuls_les_6_champs_compares_peuvent_etre_tranches() {
        assertThatIllegalArgumentException().isThrownBy(() -> new DecisionAgent(
                Map.of(Champ.NOM_D_USAGE, new Choix.RetenirSaisie()), false));
        assertThatIllegalArgumentException().isThrownBy(() -> new DecisionAgent(
                Map.of(Champ.FICHIER, new Choix.RetenirSaisie()), false));
    }

    @Test
    void une_date_se_corrige_en_jour_mois_annee_et_un_texte_en_texte() {
        Choix texte = new Choix.Corriger(new Correction.Texte("01/01/2030"));
        Choix date = new Choix.Corriger(new Correction.Date(new SaisieDate("1", "1", "2030")));

        assertThatIllegalArgumentException().isThrownBy(() -> new DecisionAgent(Map.of(Champ.DATE_EXPIRATION, texte), false));
        assertThatIllegalArgumentException().isThrownBy(() -> new DecisionAgent(Map.of(Champ.PRENOMS, date), false));
    }

    @Test
    void les_choix_ne_changent_plus_apres_la_construction() {
        Map<Champ, Choix> choix = new HashMap<>(Map.of(Champ.PRENOMS, new Choix.RetenirSaisie()));
        DecisionAgent decision = new DecisionAgent(choix, false);

        choix.clear();

        assertThat(decision.choix()).containsOnlyKeys(Champ.PRENOMS);
        assertThatThrownBy(() -> decision.choix().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void le_dossier_a_decider_porte_les_6_saisies_et_une_comparaison_seulement_s_il_est_lu() {
        Map<Champ, String> cinq = new HashMap<>(DecisionTest.SAISIES);
        cinq.remove(Champ.PRENOMS);
        NumeroDossier numero = DecisionTest.NUMERO;
        LocalDate depot = DecisionTest.LE_19_DECEMBRE_2026;
        Optional<ComparaisonIdentite> comparaison = Optional.of(DecisionTest.ECARTS);

        assertThatIllegalArgumentException().isThrownBy(() -> new DossierADecider(numero, StatutDossier.OCR_ECHEC, depot,
                cinq, Optional.empty()));
        assertThatIllegalArgumentException().isThrownBy(() -> new DossierADecider(numero, StatutDossier.OCR_ECHEC, depot,
                DecisionTest.SAISIES, comparaison));
        assertThat(new DossierADecider(numero, StatutDossier.VALIDE, depot, DecisionTest.SAISIES, comparaison).comparaison())
                .isEqualTo(comparaison);
    }

    @Test
    void une_valeur_retenue_ne_montre_pas_sa_valeur_et_n_a_de_correction_brute_que_si_elle_est_corrigee() {
        ValeurRetenue corrigee = new ValeurRetenue(Champ.LIEU_DE_NAISSANCE, OrigineValeur.CORRECTION, "Lyon 3e (69)",
                Optional.of("Lyon 3e (69)"));

        assertThat(corrigee.toString()).contains("LIEU_DE_NAISSANCE", "CORRECTION").doesNotContain("Lyon");
        assertThat(new Correction.Texte("Lyon").toString()).doesNotContain("Lyon");
        assertThatIllegalArgumentException().isThrownBy(() -> new ValeurRetenue(Champ.PRENOMS, OrigineValeur.SAISIE,
                "Marie", Optional.of("Marie")));
        assertThatIllegalArgumentException().isThrownBy(() -> new ValeurRetenue(Champ.PRENOMS, OrigineValeur.CORRECTION,
                "Marie", Optional.empty()));
    }
}
