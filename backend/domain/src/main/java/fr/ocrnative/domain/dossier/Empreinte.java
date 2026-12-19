package fr.ocrnative.domain.dossier;

/**
 * Empreinte SHA-256 du contenu d'une pièce, en hexadécimal minuscule.
 */
public record Empreinte(String sha256) {

    public static Empreinte de(byte[] contenu) {
        throw new UnsupportedOperationException("à implémenter");
    }
}
