package fr.ocrnative.infrastructure.stockage;

import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;

/**
 * Adaptateur disque du port {@link StockageDocument}. Chaque fichier porte le nom de l'UUID du dossier,
 * jamais le nom d'origine (qui n'arrive d'ailleurs pas jusqu'ici). L'écriture passe par un fichier temporaire
 * du même répertoire, puis un déplacement atomique : un fichier présent est toujours complet.
 */
public class StockageDisque implements StockageDocument {

    private final Path repertoire;

    public StockageDisque(Path repertoire) {
        this.repertoire = Objects.requireNonNull(repertoire, "repertoire").toAbsolutePath().normalize();
    }

    @Override
    public ReferenceStockage stocker(IdentifiantDossier dossier, TypeDocument type, byte[] contenu) {
        String nom = dossier.valeur().toString();
        Path cible = repertoire.resolve(nom);
        Path temporaire = null;
        try {
            Files.createDirectories(repertoire);
            if (Files.exists(cible)) {
                throw new FileAlreadyExistsException(cible.toString());
            }
            temporaire = Files.createTempFile(repertoire, ".depot-", ".tmp");
            Files.write(temporaire, contenu);
            Files.move(temporaire, cible, StandardCopyOption.ATOMIC_MOVE);
            return new ReferenceStockage(nom);
        } catch (IOException echec) {
            supprimerSansErreur(temporaire);
            throw new StockageImpossible("Écriture impossible de la pièce du dossier " + nom, echec);
        }
    }

    @Override
    public void supprimer(ReferenceStockage reference) {
        Path fichier = fichier(reference);
        try {
            Files.deleteIfExists(fichier);
        } catch (IOException echec) {
            throw new StockageImpossible("Suppression impossible de la pièce " + reference.valeur(), echec);
        }
    }

    @Override
    public byte[] lire(ReferenceStockage reference) {
        Path fichier = fichier(reference);
        try {
            return Files.readAllBytes(fichier);
        } catch (IOException echec) {
            throw new PieceIntrouvable("Lecture impossible de la pièce " + reference.valeur(), echec);
        }
    }

    /** Une référence est toujours un UUID : aucun chemin construit ne peut sortir du répertoire. */
    private Path fichier(ReferenceStockage reference) {
        String nom = reference.valeur();
        try {
            if (!UUID.fromString(nom).toString().equals(nom)) {
                throw new IllegalArgumentException("Référence de stockage invalide : " + nom);
            }
        } catch (IllegalArgumentException pasUnUuid) {
            throw new IllegalArgumentException("Référence de stockage invalide : " + nom, pasUnUuid);
        }
        return repertoire.resolve(nom);
    }

    private static void supprimerSansErreur(Path temporaire) {
        if (temporaire == null) {
            return;
        }
        try {
            Files.deleteIfExists(temporaire);
        } catch (IOException ignoree) {
            // Le fichier temporaire, caché, sera écrasé ou ignoré : l'échec d'origine prime.
        }
    }
}
