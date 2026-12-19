package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.domain.dossier.AnalyseFichier;
import fr.ocrnative.domain.dossier.TypeDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fichiers de test générés à la volée, de quelques octets ou Ko : aucune vraie pièce d'identité.
 */
class AnalysePdfBoxTest {

    private final AnalysePdfBox analyse = new AnalysePdfBox();

    @Test
    void detecte_le_jpeg_le_png_et_le_pdf_par_leur_signature() throws IOException {
        assertThat(analyse.detecterType(image("jpg"))).contains(TypeDocument.JPEG);
        assertThat(analyse.detecterType(image("png"))).contains(TypeDocument.PNG);
        assertThat(analyse.detecterType(pdf(1))).contains(TypeDocument.PDF);
    }

    @Test
    void un_png_renomme_carte_pdf_est_detecte_comme_png() throws IOException {
        // Le nom n'est jamais transmis à l'analyse : seul le contenu compte.
        assertThat(analyse.detecterType(image("png"))).contains(TypeDocument.PNG);
    }

    @Test
    void refuse_un_gif_un_executable_et_un_fichier_trop_court() throws IOException {
        assertThat(analyse.detecterType(image("gif"))).isEmpty();
        assertThat(analyse.detecterType("MZ\u0090\u0000 exécutable".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
        assertThat(analyse.detecterType(new byte[]{(byte) 0xFF, (byte) 0xD8})).isEmpty();
    }

    @Test
    void une_image_lisible_a_une_page() throws IOException {
        assertThat(analyse.analyser(image("jpg"), TypeDocument.JPEG)).isEqualTo(new AnalyseFichier(true, 1));
        assertThat(analyse.analyser(image("png"), TypeDocument.PNG)).isEqualTo(new AnalyseFichier(true, 1));
    }

    @Test
    void compte_les_pages_d_un_pdf() throws IOException {
        assertThat(analyse.analyser(pdf(1), TypeDocument.PDF)).isEqualTo(new AnalyseFichier(true, 1));
        assertThat(analyse.analyser(pdf(2), TypeDocument.PDF)).isEqualTo(new AnalyseFichier(true, 2));
    }

    @Test
    void un_pdf_tronque_est_illisible() throws IOException {
        byte[] complet = pdf(1);

        assertThat(analyse.analyser(Arrays.copyOf(complet, complet.length / 2), TypeDocument.PDF).lisible()).isFalse();
    }

    @Test
    void un_faux_jpeg_est_illisible() {
        byte[] fauxJpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9};

        assertThat(analyse.analyser(fauxJpeg, TypeDocument.JPEG).lisible()).isFalse();
    }

    @Test
    void une_image_aux_dimensions_demesurees_est_illisible_sans_etre_decodee() throws IOException {
        byte[] png = avecDimensions(image("png"), 60_000, 60_000);

        assertThat(analyse.analyser(png, TypeDocument.PNG).lisible()).isFalse();
    }

    @Test
    void une_grande_image_lisible_est_decodee_sous_echantillonnee() throws IOException {
        // 6 000 × 4 000 = 24 millions de pixels : décodée en entier, elle occuperait près de 100 Mo.
        byte[] png = image("png", 6_000, 4_000);

        assertThat(analyse.analyser(png, TypeDocument.PNG)).isEqualTo(new AnalyseFichier(true, 1));
    }

    @Test
    void le_sous_echantillonnage_ramene_le_decodage_a_4_millions_de_pixels_au_plus() {
        assertThat(AnalysePdfBox.facteurDeSousEchantillonnage(1_000)).isEqualTo(1);
        assertThat(AnalysePdfBox.facteurDeSousEchantillonnage(4_000_000)).isEqualTo(1);
        assertThat(AnalysePdfBox.facteurDeSousEchantillonnage(4_000_001)).isEqualTo(2);
        assertThat(AnalysePdfBox.facteurDeSousEchantillonnage(24_000_000)).isEqualTo(3);
        assertThat(AnalysePdfBox.facteurDeSousEchantillonnage(50_000_000)).isEqualTo(4);
    }

    private static byte[] image(String format) throws IOException {
        return image(format, 8, 5);
    }

    private static byte[] image(String format, int largeur, int hauteur) throws IOException {
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_BYTE_GRAY);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, sortie)).isTrue();
        return sortie.toByteArray();
    }

    private static byte[] pdf(int pages) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            for (int page = 0; page < pages; page++) {
                document.addPage(new PDPage());
            }
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    /** Réécrit la largeur et la hauteur de l'en-tête IHDR d'un PNG, CRC compris. */
    private static byte[] avecDimensions(byte[] png, int largeur, int hauteur) {
        byte[] modifie = png.clone();
        ByteBuffer tampon = ByteBuffer.wrap(modifie);
        int debutIhdr = 8 + 4; // signature, puis longueur du bloc
        tampon.putInt(debutIhdr + 4, largeur);
        tampon.putInt(debutIhdr + 8, hauteur);
        CRC32 crc = new CRC32();
        crc.update(modifie, debutIhdr, 4 + 13);
        tampon.putInt(debutIhdr + 4 + 13, (int) crc.getValue());
        return modifie;
    }
}
