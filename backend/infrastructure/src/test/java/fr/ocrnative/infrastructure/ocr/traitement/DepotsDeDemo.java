package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Dépôt de l'identité de démo (Dupont / Hélène, Louise) avec une carte de demo/cartes. */
final class DepotsDeDemo {

    /** Valeurs d'identité qui ne doivent jamais apparaître dans les journaux. */
    static final String[] DONNEES_PERSONNELLES = {"Dupont", "DUPONT", "Hélène", "HELENE", "Louise", "LOUISE", "AB12CD345",
            "Lyon", "LYON"};

    private DepotsDeDemo() {
    }

    static NumeroDossier deposer(DeposerDossier depot, String carte) {
        try {
            return deposer(depot, Files.readAllBytes(Path.of("../../demo/cartes", carte)));
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    static NumeroDossier deposer(DeposerDossier depot, byte[] image) {
        SaisieIdentite identite = new SaisieIdentite("Dupont", null, "Hélène, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        return ((ResultatDepot.Depose) depot.deposer(new DemandeDepot(identite, image))).numero();
    }

    /** PNG qui n'est pas une image de démo. */
    static byte[] pngQuelconque() {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try {
            ImageIO.write(new BufferedImage(40, 25, BufferedImage.TYPE_INT_RGB), "png", sortie);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        return sortie.toByteArray();
    }
}
