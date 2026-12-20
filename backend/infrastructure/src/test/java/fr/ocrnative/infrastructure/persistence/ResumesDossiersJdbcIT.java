package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lecture des résumés pour la vue agent (US-10.1, #103) : tri, filtre, comptage des erreurs, cause.
 * La base est partagée par tous les tests d'intégration : chaque test crée ses dossiers dans des années à lui
 * et ne regarde que celles-ci dans le résultat, qui contient aussi les dossiers des autres tests.
 */
@IntegrationTest
class ResumesDossiersJdbcIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus CONFORMES = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("HELENE, LOUISE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.lue("LYON (69)"), ValeurLue.lue("AB12CD345"), ValeurLue.lue("03 05 2033"));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));

    @Autowired
    private ResumesDossiersJdbc resumes;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void mettreDeCoteLesDossiersDesAutresTests() {
        jdbc.sql("UPDATE dossier SET prochaine_tentative_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'SOUMIS'").update();
        jdbc.sql("UPDATE dossier SET debut_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'OCR_EN_COURS'").update();
    }

    private static IdentiteDeclaree identite() {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", null, "Hélène, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> Instant.parse("2026-12-20T12:00:00Z")))
                .identite();
    }

    /** Dossier SOUMIS déposé le 19 décembre de {@code annee}, prêt aussitôt. */
    private Dossier depose(int annee) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("f".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Dossier dossier = Dossier.soumettre(id, dossiers.prochainNumero(annee), Instant.parse(annee + "-12-19T09:00:00Z"),
                identite(), piece);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    /** Dossier déposé, réservé, puis dont l'issue de lecture est enregistrée avec sa comparaison. */
    private Dossier lu(int annee, LectureOcr lecture) {
        Dossier depose = depose(annee);
        Instant reservation = Instant.parse(annee + "-12-19T09:00:00Z");
        Dossier enCours = dossiers.reserverPourLecture(reservation, 1).getFirst();
        assertThat(enCours.numero()).isEqualTo(depose.numero());
        Dossier issue = enCours.enregistrerLecture(lecture, reservation.plusSeconds(2), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
        return issue;
    }

    /** Résumés des seules années données, dans l'ordre renvoyé. */
    private List<ResumeDossier> resumesDes(Optional<StatutDossier> statut, int... annees) {
        return resumes.lister(statut).stream()
                .filter(resume -> java.util.Arrays.stream(annees).anyMatch(annee -> annee == resume.numero().annee()))
                .toList();
    }

    @Test
    void la_liste_complete_va_du_plus_recent_au_plus_ancien_avec_erreurs_et_cause() {
        Dossier echec = lu(2011, new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        Dossier conforme = lu(2011, new LectureOcr.Reussie(CONFORMES));
        Dossier ecarts = lu(2011, new LectureOcr.Reussie(TROIS_ECARTS));
        Dossier soumis = depose(2011);
        LocalDate depot = LocalDate.of(2011, 12, 19);

        assertThat(resumesDes(Optional.empty(), 2011)).containsExactly(
                new ResumeDossier(soumis.numero(), depot, StatutDossier.SOUMIS, Optional.empty(), Optional.empty()),
                new ResumeDossier(ecarts.numero(), depot, StatutDossier.OCR_TERMINE, Optional.of(3), Optional.empty()),
                new ResumeDossier(conforme.numero(), depot, StatutDossier.OCR_TERMINE, Optional.of(0), Optional.empty()),
                new ResumeDossier(echec.numero(), depot, StatutDossier.OCR_ECHEC, Optional.empty(),
                        Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU)));
    }

    @Test
    void le_filtre_ne_garde_que_le_statut_demande() {
        Dossier echec = lu(2012, new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        lu(2012, new LectureOcr.Reussie(CONFORMES));
        depose(2012);

        assertThat(resumesDes(Optional.of(StatutDossier.OCR_ECHEC), 2012)).extracting(ResumeDossier::numero)
                .containsExactly(echec.numero());
        assertThat(resumes.lister(Optional.of(StatutDossier.OCR_ECHEC)))
                .allSatisfy(resume -> assertThat(resume.statut()).isEqualTo(StatutDossier.OCR_ECHEC));
    }

    @Test
    void un_dossier_lu_pas_encore_compare_a_un_nombre_d_erreurs_inconnu_et_un_dossier_en_cours_aussi() {
        Dossier luSansComparaison = lu(2013, new LectureOcr.Reussie(TROIS_ECARTS));
        jdbc.sql("DELETE FROM comparaison_champ WHERE dossier_id = :id").param("id", luSansComparaison.id().valeur()).update();
        Dossier enCours = depose(2013);
        dossiers.reserverPourLecture(Instant.parse("2013-12-19T09:00:00Z"), 1);

        assertThat(resumesDes(Optional.empty(), 2013)).containsExactly(
                new ResumeDossier(enCours.numero(), LocalDate.of(2013, 12, 19), StatutDossier.OCR_EN_COURS,
                        Optional.empty(), Optional.empty()),
                new ResumeDossier(luSansComparaison.numero(), LocalDate.of(2013, 12, 19), StatutDossier.OCR_TERMINE,
                        Optional.empty(), Optional.empty()));
    }

    @Test
    void le_dossier_de_l_annee_suivante_vient_avant_meme_avec_une_sequence_plus_petite() {
        jdbc.sql("INSERT INTO compteur_numero_dossier (annee, dernier) VALUES (2014, 998)").update();
        Dossier finDAnnee = depose(2014);
        Dossier debutDAnnee = depose(2015);

        assertThat(finDAnnee.numero()).isEqualTo(new NumeroDossier(2014, 999));
        assertThat(resumesDes(Optional.empty(), 2014, 2015)).extracting(ResumeDossier::numero)
                .containsExactly(debutDAnnee.numero(), finDAnnee.numero());
    }

    @Test
    void sans_dossier_au_statut_demande_la_liste_est_vide() {
        depose(2016);

        assertThat(resumesDes(Optional.of(StatutDossier.OCR_TERMINE), 2016)).isEmpty();
    }
}
