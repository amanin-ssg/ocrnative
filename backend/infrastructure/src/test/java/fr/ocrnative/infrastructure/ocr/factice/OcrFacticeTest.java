package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static fr.ocrnative.domain.ocr.ValeurLue.lue;
import static org.assertj.core.api.Assertions.assertThat;

class OcrFacticeTest {

    /** Les images de démo, à la racine du dépôt ; les tests Maven tournent dans backend/infrastructure. */
    static final Path CARTES = Path.of("../../demo/cartes");

    private static final FixturesOcrFactice FIXTURES = FixturesOcrFactice.charger("ocr-factice");

    private static OcrFactice ocr(CasFactice casParDefaut) {
        return new OcrFactice(FIXTURES, casParDefaut, Duration.ZERO, new AnalysePdfBox());
    }

    private static LectureOcr lireImage(String image) throws IOException {
        return ocr(CasFactice.CONFORME).lire(new DocumentALire(TypeDocument.PNG, Files.readAllBytes(CARTES.resolve(image))));
    }

    private static byte[] autreImage() throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", sortie);
        return sortie.toByteArray();
    }

    @Test
    void la_carte_conforme_donne_les_valeurs_telles_qu_imprimees() throws IOException {
        assertThat(lireImage("carte-conforme.png")).isEqualTo(new LectureOcr.Reussie(new ChampsLus(
                lue("DUPONT"), lue("HELENE, LOUISE"), lue("14 07 1990"), lue("LYON (69)"), lue("AB12CD345"),
                lue("03 05 2033"))));
    }

    @Test
    void la_carte_a_ecarts_donne_les_prenoms_marie_le_numero_ab12cd845_et_un_lieu_illisible() throws IOException {
        assertThat(lireImage("carte-ecarts.png")).isEqualTo(new LectureOcr.Reussie(new ChampsLus(
                lue("DUPONT"), lue("MARIE"), lue("14 07 1990"), ValeurLue.illisible(), lue("AB12CD845"),
                lue("03 05 2033"))));
    }

    @Test
    void la_carte_en_echec_n_est_pas_reconnue() throws IOException {
        assertThat(lireImage("carte-echec.png")).isEqualTo(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
    }

    @Test
    void un_fichier_inconnu_recoit_le_cas_par_defaut() throws IOException {
        LectureOcr lecture = ocr(CasFactice.ECARTS).lire(new DocumentALire(TypeDocument.PNG, autreImage()));

        assertThat(lecture).isEqualTo(FIXTURES.lectures().get(CasFactice.ECARTS));
    }

    @ParameterizedTest
    @EnumSource(CasFactice.class)
    void chaque_cas_par_defaut_rejoue_sa_fixture(CasFactice cas) throws IOException {
        assertThat(ocr(cas).lire(new DocumentALire(TypeDocument.PNG, autreImage())))
                .isEqualTo(FIXTURES.lectures().get(cas));
    }

    @Test
    void le_cas_indisponible_est_un_echec_relancable() {
        assertThat(FIXTURES.lectures().get(CasFactice.INDISPONIBLE))
                .isEqualTo(new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE));
    }

    @Test
    void un_contenu_vide_ou_qui_ne_correspond_pas_a_son_type_n_est_pas_reconnu() throws IOException {
        LectureOcr.Echouee nonReconnu = new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);

        assertThat(ocr(CasFactice.CONFORME).lire(new DocumentALire(TypeDocument.PNG, new byte[0]))).isEqualTo(nonReconnu);
        assertThat(ocr(CasFactice.CONFORME).lire(new DocumentALire(TypeDocument.PDF, autreImage()))).isEqualTo(nonReconnu);
        assertThat(ocr(CasFactice.CONFORME).lire(new DocumentALire(TypeDocument.JPEG, new byte[]{1, 2, 3})))
                .isEqualTo(nonReconnu);
    }

    @Test
    void le_delai_simule_est_respecte() throws IOException {
        OcrFactice lent = new OcrFactice(FIXTURES, CasFactice.CONFORME, Duration.ofMillis(300), new AnalysePdfBox());
        byte[] image = autreImage();

        Instant debut = Instant.now();
        lent.lire(new DocumentALire(TypeDocument.PNG, image));

        assertThat(Duration.between(debut, Instant.now())).isGreaterThanOrEqualTo(Duration.ofMillis(300));
    }

    @Test
    void interrompu_pendant_le_delai_il_rend_un_echec_relancable_sans_exception() throws IOException {
        OcrFactice lent = new OcrFactice(FIXTURES, CasFactice.CONFORME, Duration.ofSeconds(30), new AnalysePdfBox());
        byte[] image = autreImage();

        Thread.currentThread().interrupt();
        try {
            assertThat(lent.lire(new DocumentALire(TypeDocument.PNG, image)))
                    .isEqualTo(new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE));
            assertThat(Thread.currentThread().isInterrupted()).as("l'interruption est conservée").isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
