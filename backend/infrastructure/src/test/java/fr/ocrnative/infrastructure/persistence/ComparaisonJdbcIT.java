package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.domain.comparaison.Comparaison;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.ReglesDeLecture;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Comparaison enregistrée avec la lecture (US-9.3, #94) : table comparaison_champ (V4), aller-retour, atomicité
 * avec le passage à OCR_TERMINE, rattrapage des dossiers lus avant #94.
 */
@IntegrationTest
class ComparaisonJdbcIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final Instant A_10H = Instant.parse("2002-03-01T09:00:00Z");
    /** Lecture du cas « écarts » : prénoms différents, lieu illisible, numéro différent, expiration absente. */
    private static final ChampsLus ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.absente());

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void mettreDeCoteLesDossiersDesAutresTests() {
        jdbc.sql("UPDATE dossier SET prochaine_tentative_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'SOUMIS'").update();
        jdbc.sql("UPDATE dossier SET debut_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'OCR_EN_COURS'").update();
    }

    @AfterEach
    void retirerLaPanne() {
        jdbc.sql("DROP TRIGGER IF EXISTS panne_comparaison ON comparaison_champ").update();
        jdbc.sql("DROP FUNCTION IF EXISTS panne_comparaison()").update();
    }

    private static IdentiteDeclaree identite() {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", "Martin", "Hélène, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> Instant.parse("2026-12-20T12:00:00Z")))
                .identite();
    }

    /** Dossier déposé, réservé, puis lu avec {@code lecture} : l'issue n'est pas encore enregistrée. */
    private Dossier lu(LectureOcr lecture) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("e".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        dossiers.enregistrer(Dossier.soumettre(id, dossiers.prochainNumero(2002), A_10H, identite(), piece));
        Dossier enCours = dossiers.reserverPourLecture(A_10H, 1).getFirst();
        return enCours.enregistrerLecture(lecture, A_10H.plusSeconds(2), REGLES);
    }

    /** Dossier OCR_TERMINE enregistré sans comparaison, comme un dossier lu avant la mise en service de #94. */
    private Dossier luAvantLaComparaison() {
        Dossier lu = lu(new LectureOcr.Reussie(ECARTS));
        dossiers.enregistrerIssueDeLecture(lu, lu.comparer());
        jdbc.sql("DELETE FROM comparaison_champ WHERE dossier_id = :id").param("id", lu.id().valeur()).update();
        return lu;
    }

    @Test
    void une_lecture_reussie_est_enregistree_avec_sa_comparaison_de_6_champs_relue_a_l_identique() {
        Dossier lu = lu(new LectureOcr.Reussie(ECARTS));
        ComparaisonIdentite comparaison = lu.comparer().orElseThrow();

        assertThat(dossiers.enregistrerIssueDeLecture(lu, Optional.of(comparaison))).isTrue();

        assertThat(dossiers.parNumero(lu.numero()).orElseThrow().statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(dossiers.comparaisonDe(lu.numero())).contains(comparaison);
        assertThat(comparaison).isEqualTo(Comparaison.de(lu.identite(), ECARTS));
        assertThat(comparaison.nombreDErreurs()).isEqualTo(4);
    }

    @Test
    void la_table_garde_6_lignes_dans_l_ordre_du_formulaire_avec_verdict_et_motif() {
        Dossier lu = lu(new LectureOcr.Reussie(ECARTS));
        dossiers.enregistrerIssueDeLecture(lu, lu.comparer());

        List<Map<String, Object>> lignes = jdbc.sql("""
                        SELECT champ, valeur_saisie, valeur_lue, verdict, motif FROM comparaison_champ
                        WHERE dossier_id = :id ORDER BY ordre""")
                .param("id", lu.id().valeur()).query().listOfRows();

        assertThat(lignes).extracting(ligne -> ligne.get("champ")).containsExactly("nomDeNaissance", "prenoms",
                "dateDeNaissance", "lieuDeNaissance", "numeroDocument", "dateExpiration");
        assertThat(lignes.get(1)).containsEntry("valeur_saisie", "Hélène, Louise").containsEntry("valeur_lue", "MARIE")
                .containsEntry("verdict", "EN_ERREUR").containsEntry("motif", "VALEURS_DIFFERENTES");
        assertThat(lignes.get(2)).containsEntry("valeur_saisie", "14/07/1990").containsEntry("verdict", "CONFORME")
                .containsEntry("motif", null);
        assertThat(lignes.get(3)).containsEntry("valeur_lue", null).containsEntry("motif", "NON_LU_ILLISIBLE");
    }

    @Test
    void un_echec_ou_une_relance_n_ont_pas_de_comparaison() {
        Dossier echoue = lu(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        assertThat(dossiers.enregistrerIssueDeLecture(echoue, Optional.empty())).isTrue();
        Dossier relance = lu(new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE));
        assertThat(dossiers.enregistrerIssueDeLecture(relance, Optional.empty())).isTrue();

        assertThat(dossiers.comparaisonDe(echoue.numero())).isEmpty();
        assertThat(dossiers.comparaisonDe(relance.numero())).isEmpty();
    }

    @Test
    void la_comparaison_doit_accompagner_un_dossier_OCR_TERMINE_et_lui_seul() {
        Dossier termine = lu(new LectureOcr.Reussie(ECARTS));
        Dossier echoue = lu(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));

        assertThatThrownBy(() -> dossiers.enregistrerIssueDeLecture(termine, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> dossiers.enregistrerIssueDeLecture(echoue, termine.comparer()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(dossiers.parNumero(termine.numero()).orElseThrow().statut()).isEqualTo(StatutDossier.OCR_EN_COURS);
    }

    @Test
    void si_la_comparaison_ne_peut_pas_etre_ecrite_le_dossier_reste_OCR_EN_COURS_sans_valeurs_lues() {
        jdbc.sql("""
                CREATE FUNCTION panne_comparaison() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'panne simulée'; END $$""").update();
        jdbc.sql("""
                CREATE TRIGGER panne_comparaison BEFORE INSERT ON comparaison_champ
                FOR EACH ROW EXECUTE FUNCTION panne_comparaison()""").update();
        Dossier lu = lu(new LectureOcr.Reussie(ECARTS));

        assertThatThrownBy(() -> dossiers.enregistrerIssueDeLecture(lu, lu.comparer()))
                .isInstanceOf(RuntimeException.class);

        // la lecture sera abandonnée après le délai, puis relancée
        assertThat(dossiers.parNumero(lu.numero()).orElseThrow().statut()).isEqualTo(StatutDossier.OCR_EN_COURS);
        assertThat(jdbc.sql("SELECT count(*) FROM lecture_ocr WHERE dossier_id = :id").param("id", lu.id().valeur())
                .query(Long.class).single()).isZero();
        assertThat(dossiers.comparaisonDe(lu.numero())).isEmpty();
    }

    @Test
    void un_dossier_lu_avant_la_comparaison_est_rattrape_une_seule_fois() {
        Dossier luAvant = luAvantLaComparaison();
        assertThat(dossiers.comparaisonDe(luAvant.numero())).isEmpty();

        assertThat(dossiers.terminesSansComparaison(1000)).extracting(Dossier::numero).contains(luAvant.numero());
        Dossier aRattraper = dossiers.parNumero(luAvant.numero()).orElseThrow();
        ComparaisonIdentite comparaison = aRattraper.comparer().orElseThrow();

        assertThat(dossiers.enregistrerComparaison(aRattraper, comparaison)).isTrue();
        assertThat(dossiers.enregistrerComparaison(aRattraper, comparaison)).isFalse();

        assertThat(dossiers.comparaisonDe(luAvant.numero())).contains(comparaison);
        assertThat(dossiers.terminesSansComparaison(1000)).extracting(Dossier::numero).doesNotContain(luAvant.numero());
    }

    @Test
    void le_rattrapage_ne_compare_pas_un_dossier_qui_n_est_pas_OCR_TERMINE() {
        Dossier termine = lu(new LectureOcr.Reussie(ECARTS));
        Dossier echoue = lu(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        dossiers.enregistrerIssueDeLecture(echoue, Optional.empty());

        assertThat(dossiers.enregistrerComparaison(echoue, termine.comparer().orElseThrow())).isFalse();
        assertThat(dossiers.terminesSansComparaison(1000)).extracting(Dossier::numero).doesNotContain(echoue.numero());
        assertThat(dossiers.comparaisonDe(echoue.numero())).isEmpty();
    }

    @Test
    void le_rattrapage_prend_au_plus_un_lot() {
        luAvantLaComparaison();
        luAvantLaComparaison();

        assertThat(dossiers.terminesSansComparaison(1)).hasSize(1);
        assertThatThrownBy(() -> dossiers.terminesSansComparaison(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
