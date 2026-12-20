package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.SuiviOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Traitement automatique (US-8.4, #83) : application démarrée avec le faux fournisseur, traitement actif.
 * Contexte fermé après la classe, pour que son traitement ne lise pas les dossiers des autres tests.
 */
@IntegrationTest
@TestPropertySource(properties = {"ocrnative.ocr.traitement.actif=true", "ocrnative.ocr.traitement.periode=200ms",
        "ocrnative.ocr.factice.delai=1s"})
@DirtiesContext
@ExtendWith(OutputCaptureExtension.class)
class TraitementOcrIT {

    @Autowired
    private DeposerDossier depot;

    @Autowired
    private DossiersJdbc dossiers;

    @Test
    void un_dossier_depose_passe_seul_en_OCR_TERMINE_en_moins_de_15_s_et_le_journal_le_montre(CapturedOutput journal) {
        NumeroDossier numero = DepotsDeDemo.deposer(depot, "carte-conforme.png");

        await().atMost(Duration.ofSeconds(15))
                .until(() -> dossiers.parNumero(numero).orElseThrow().statut() == StatutDossier.OCR_TERMINE);

        assertThat(dossiers.parNumero(numero).orElseThrow().ocr()).isInstanceOfSatisfying(SuiviOcr.Terminee.class,
                terminee -> assertThat(terminee.champs().nomDeNaissance()).isEqualTo(ValeurLue.lue("DUPONT")));
        assertThat(journal.getOut()).doesNotContain(DepotsDeDemo.DONNEES_PERSONNELLES);
        // #94 : comparé avec la lecture, journalisé sans valeur
        assertThat(dossiers.comparaisonDe(numero)).hasValueSatisfying(comparaison -> {
            assertThat(comparaison.champs()).hasSize(6);
            assertThat(comparaison.toutEstConforme()).isTrue();
        });
        await().atMost(Duration.ofSeconds(2)).until(() ->
                journal.getOut().contains("Dossier " + numero.valeur() + " comparé : 0 champ(s) en erreur"));
        // #90 : la lecture en cours est journalisée dès la réservation, environ le délai du faux (1 s) avant l'issue
        Instant enCours = horodatage(journal, "Lecture OCR : dossier " + numero.valeur() + " OCR_EN_COURS, essai 1");
        Instant termine = horodatage(journal, "Lecture OCR : dossier " + numero.valeur() + " OCR_TERMINE, essai 1");
        assertThat(Duration.between(enCours, termine)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(5));
    }

    /** Horodatage (début de ligne, format ISO de Spring Boot) de la seule ligne du journal qui contient le texte. */
    private static Instant horodatage(CapturedOutput journal, String texte) {
        List<String> lignes = journal.getOut().lines().filter(ligne -> ligne.contains(texte)).toList();
        assertThat(lignes).as(texte).hasSize(1);
        return OffsetDateTime.parse(lignes.getFirst().substring(0, lignes.getFirst().indexOf(' '))).toInstant();
    }

    @Test
    void une_carte_qui_n_est_pas_une_cni_finit_en_OCR_ECHEC_sans_relance(CapturedOutput journal) {
        NumeroDossier numero = DepotsDeDemo.deposer(depot, "carte-echec.png");

        await().atMost(Duration.ofSeconds(15))
                .until(() -> dossiers.parNumero(numero).orElseThrow().statut() == StatutDossier.OCR_ECHEC);

        assertThat(journal.getOut())
                .contains("Lecture OCR : dossier " + numero.valeur() + " OCR_ECHEC, essai 1, cause DOCUMENT_NON_RECONNU")
                .doesNotContain(DepotsDeDemo.DONNEES_PERSONNELLES)
                .doesNotContain("Dossier " + numero.valeur() + " comparé");
        assertThat(dossiers.comparaisonDe(numero)).isEmpty();
    }

    @Test
    void la_carte_avec_ecarts_de_la_demo_est_comparee_avec_3_champs_en_erreur(CapturedOutput journal) {
        NumeroDossier numero = DepotsDeDemo.deposer(depot, "carte-ecarts.png");

        await().atMost(Duration.ofSeconds(15)).until(() -> dossiers.comparaisonDe(numero).isPresent());

        assertThat(dossiers.parNumero(numero).orElseThrow().statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(dossiers.comparaisonDe(numero).orElseThrow().nombreDErreurs()).isEqualTo(3);
        await().atMost(Duration.ofSeconds(2)).until(() ->
                journal.getOut().contains("Dossier " + numero.valeur() + " comparé : 3 champ(s) en erreur"));
        assertThat(journal.getOut()).doesNotContain("MARIE", "AB12CD845");
    }
}
