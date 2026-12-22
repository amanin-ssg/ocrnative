package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.application.port.out.RenduImpossible;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Rendu d'un PDF d'une page en PNG à 150 dpi (US-11.3, #116), sur des PDF synthétiques. */
class RenduPdfBoxTest {

    /** Format ID-1 d'une carte d'identité : 85,6 × 54 mm, soit 242,6 × 153 points. */
    private static final PDRectangle CARTE = new PDRectangle(242.6f, 153f);

    private final RenduPdfBox rendu = new RenduPdfBox();

    /** PDF d'une page à la taille donnée, avec un rectangle noir dans le coin haut gauche. */
    static byte[] pdf(PDRectangle taille) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(taille);
            document.addPage(page);
            try (PDPageContentStream contenu = new PDPageContentStream(document, page)) {
                contenu.setNonStrokingColor(Color.BLACK);
                contenu.addRect(0, taille.getHeight() - 20, 40, 20);
                contenu.fill();
            }
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    @Test
    void la_page_est_rendue_en_png_a_150_dpi() throws IOException {
        byte[] png = rendu.premierePageEnPng(pdf(CARTE));

        assertThat(png).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        // 242,6 pt / 72 × 150 = 505 px ; 153 pt / 72 × 150 = 318,75 px
        assertThat(image.getWidth()).isBetween(505, 506);
        assertThat(image.getHeight()).isBetween(318, 319);
        assertThat(new Color(image.getRGB(5, 5))).isEqualTo(Color.BLACK);
        assertThat(new Color(image.getRGB(image.getWidth() - 5, image.getHeight() - 5))).isEqualTo(Color.WHITE);
    }

    @Test
    void un_contenu_qui_n_est_pas_un_pdf_leve_rendu_impossible_sans_le_contenu_dans_le_message() {
        byte[] illisible = "%PDF-1.7 Dupont AB12CD345 tronqué".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> rendu.premierePageEnPng(illisible))
                .isInstanceOf(RenduImpossible.class)
                .message().doesNotContain("Dupont", "AB12CD345");
    }

    @Test
    void une_page_demesuree_n_est_pas_rendue() throws IOException {
        // 14 400 × 14 400 points (200 pouces) : 30 000 × 30 000 pixels à 150 dpi, bien au-delà de la limite
        byte[] geant = pdf(new PDRectangle(14_400f, 14_400f));

        assertThatThrownBy(() -> rendu.premierePageEnPng(geant)).isInstanceOf(RenduImpossible.class);
    }
}
