package fr.ocrnative.domain.dossier;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Empreinte SHA-256 du contenu d'une pièce, en hexadécimal minuscule.
 */
public record Empreinte(String sha256) {

    private static final Pattern SHA256_HEXADECIMAL = Pattern.compile("[0-9a-f]{64}");

    public Empreinte {
        Objects.requireNonNull(sha256, "sha256");
        if (!SHA256_HEXADECIMAL.matcher(sha256).matches()) {
            throw new IllegalArgumentException("Empreinte SHA-256 attendue en hexadécimal minuscule : " + sha256);
        }
    }

    public static Empreinte de(byte[] contenu) {
        try {
            return new Empreinte(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu)));
        } catch (NoSuchAlgorithmException sha256Absent) {
            // Toute JVM conforme fournit SHA-256.
            throw new IllegalStateException(sha256Absent);
        }
    }
}
