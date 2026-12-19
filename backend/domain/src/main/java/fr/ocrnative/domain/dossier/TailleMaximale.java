package fr.ocrnative.domain.dossier;

/**
 * Taille maximale d'une pièce, en octets (1 Mo = 1 048 576 octets, comme DataSize de Spring).
 */
public record TailleMaximale(long octets) {

    private static final long UN_MO = 1024L * 1024L;

    public static final TailleMaximale PAR_DEFAUT = new TailleMaximale(10 * UN_MO);

    public TailleMaximale {
        if (octets <= 0) {
            throw new IllegalArgumentException("La taille maximale doit être positive : " + octets);
        }
    }

    public boolean estDepasseePar(long taille) {
        return taille > octets;
    }
}
