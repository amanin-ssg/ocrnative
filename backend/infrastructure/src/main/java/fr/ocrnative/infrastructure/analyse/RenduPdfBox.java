package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.application.port.out.RenduDocument;
import fr.ocrnative.application.port.out.RenduImpossible;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Adaptateur du port {@link RenduDocument} par Apache PDFBox (#116) : la première page, à 150 dpi, en PNG.
 * Les messages d'erreur ne contiennent jamais le contenu du document.
 */
public class RenduPdfBox implements RenduDocument {

    static final int DPI = 150;
    private static final float POINTS_PAR_POUCE = 72f;

    /** Même plafond que l'analyse au dépôt : au-delà, l'image occuperait des centaines de Mo en mémoire. */
    static final long PIXELS_MAXIMUM = AnalysePdfBox.PIXELS_MAXIMUM;

    @Override
    public byte[] premierePageEnPng(byte[] pdf) {
        // Cache de PDFBox sur fichier temporaire, comme à l'analyse : un PDF piégé ne gonfle pas le tas.
        try (PDDocument document = Loader.loadPDF(pdf, "", null, null, IOUtils.createTempFileOnlyStreamCache())) {
            if (document.getNumberOfPages() < 1) {
                throw new RenduImpossible("PDF sans page", null);
            }
            PDRectangle page = document.getPage(0).getCropBox();
            double largeur = Math.ceil(page.getWidth() / POINTS_PAR_POUCE * DPI);
            double hauteur = Math.ceil(page.getHeight() / POINTS_PAR_POUCE * DPI);
            if (largeur * hauteur > PIXELS_MAXIMUM) {
                throw new RenduImpossible("Page trop grande pour être rendue : " + (long) largeur + " × "
                        + (long) hauteur + " pixels", null);
            }
            BufferedImage image = new PDFRenderer(document).renderImageWithDPI(0, DPI, ImageType.RGB);
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            if (!ImageIO.write(image, "png", png)) {
                throw new RenduImpossible("Aucun encodeur PNG disponible", null);
            }
            return png.toByteArray();
        } catch (IOException | RuntimeException echec) {
            if (echec instanceof RenduImpossible impossible) {
                throw impossible;
            }
            // le message de PDFBox peut citer le contenu : seule la classe est gardée
            throw new RenduImpossible("Rendu impossible du PDF : " + echec.getClass().getName(), null);
        }
    }
}
