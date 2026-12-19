package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.domain.dossier.AnalyseFichier;
import fr.ocrnative.domain.dossier.TypeDocument;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Optional;

/**
 * Adaptateur du port {@link AnalyseDocument} : signature des fichiers, PDF par Apache PDFBox, images par ImageIO.
 */
public class AnalysePdfBox implements AnalyseDocument {

    private static final byte[] SIGNATURE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] SIGNATURE_PDF = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] MARQUEUR_EOF = {'%', '%', 'E', 'O', 'F'};
    private static final int FIN_PDF_RECHERCHEE = 1024;

    /**
     * Au-delà, l'image n'est pas décodée (elle occuperait des centaines de Mo en mémoire) et vaut illisible.
     * 50 millions de pixels couvrent largement le scan d'une carte à 1200 ppp.
     */
    static final long PIXELS_MAXIMUM = 50_000_000L;

    /**
     * Pour juger de la lisibilité, l'image est décodée sous-échantillonnée à 4 millions de pixels au plus
     * (16 Mo en mémoire) : le fichier entier est lu et décompressé, mais sans allouer l'image pleine résolution.
     */
    static final long PIXELS_DECODES_MAXIMUM = 4_000_000L;

    private static final AnalyseFichier ILLISIBLE = new AnalyseFichier(false, 0);

    @Override
    public Optional<TypeDocument> detecterType(byte[] contenu) {
        if (commencePar(contenu, SIGNATURE_JPEG)) {
            return Optional.of(TypeDocument.JPEG);
        }
        if (commencePar(contenu, SIGNATURE_PNG)) {
            return Optional.of(TypeDocument.PNG);
        }
        if (commencePar(contenu, SIGNATURE_PDF)) {
            return Optional.of(TypeDocument.PDF);
        }
        return Optional.empty();
    }

    @Override
    public AnalyseFichier analyser(byte[] contenu, TypeDocument type) {
        return switch (type) {
            case PDF -> analyserPdf(contenu);
            case JPEG, PNG -> analyserImage(contenu);
        };
    }

    /**
     * PDFBox répare silencieusement un PDF tronqué (analyse de secours) : on exige donc aussi le marqueur
     * de fin %%EOF dans le dernier Ko, comme le fait un lecteur strict.
     */
    private static AnalyseFichier analyserPdf(byte[] contenu) {
        if (!seTermineParEof(contenu)) {
            return ILLISIBLE;
        }
        // Cache de PDFBox sur fichier temporaire : un PDF piégé ne gonfle pas le tas.
        try (PDDocument document = Loader.loadPDF(contenu, "", null, null, IOUtils.createTempFileOnlyStreamCache())) {
            return new AnalyseFichier(true, document.getNumberOfPages());
        } catch (IOException | RuntimeException illisible) {
            return ILLISIBLE;
        }
    }

    private static AnalyseFichier analyserImage(byte[] contenu) {
        try (ImageInputStream flux = ImageIO.createImageInputStream(new ByteArrayInputStream(contenu))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(flux);
            if (!lecteurs.hasNext()) {
                return ILLISIBLE;
            }
            ImageReader lecteur = lecteurs.next();
            try {
                lecteur.setInput(flux, true, true);
                long pixels = (long) lecteur.getWidth(0) * lecteur.getHeight(0);
                if (pixels <= 0 || pixels > PIXELS_MAXIMUM) {
                    return ILLISIBLE;
                }
                ImageReadParam parametres = lecteur.getDefaultReadParam();
                int facteur = facteurDeSousEchantillonnage(pixels);
                parametres.setSourceSubsampling(facteur, facteur, 0, 0);
                lecteur.read(0, parametres);
                return new AnalyseFichier(true, 1);
            } finally {
                lecteur.dispose();
            }
        } catch (IOException | RuntimeException illisible) {
            return ILLISIBLE;
        }
    }

    /** Facteur n tel que l'image décodée une ligne et une colonne sur n tienne dans PIXELS_DECODES_MAXIMUM. */
    static int facteurDeSousEchantillonnage(long pixels) {
        return (int) Math.max(1, Math.ceil(Math.sqrt((double) pixels / PIXELS_DECODES_MAXIMUM)));
    }

    private static boolean seTermineParEof(byte[] contenu) {
        int debut = Math.max(0, contenu.length - FIN_PDF_RECHERCHEE);
        for (int i = contenu.length - MARQUEUR_EOF.length; i >= debut; i--) {
            if (Arrays.equals(contenu, i, i + MARQUEUR_EOF.length, MARQUEUR_EOF, 0, MARQUEUR_EOF.length)) {
                return true;
            }
        }
        return false;
    }

    private static boolean commencePar(byte[] contenu, byte[] signature) {
        return contenu.length >= signature.length
                && Arrays.equals(contenu, 0, signature.length, signature, 0, signature.length);
    }
}
