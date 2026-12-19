package fr.ocrnative.domain.ocr;

import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.Arrays;
import java.util.Objects;

/**
 * Document confié au fournisseur OCR : son type détecté par le contenu et son contenu.
 *
 * @apiNote le contenu (jusqu'à 10 Mo) n'est pas copié : ni l'appelant ni le fournisseur ne doivent le modifier.
 * Il peut être vide, ou ne pas être du type annoncé : le fournisseur répond alors par un échec, sans exception. L'égalité compare
 * le contenu octet par octet ; {@code toString} n'en donne que la taille.
 */
public record DocumentALire(TypeDocument type, byte[] contenu) {

    public DocumentALire {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(contenu, "contenu");
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof DocumentALire document
                && type == document.type
                && Arrays.equals(contenu, document.contenu);
    }

    @Override
    public int hashCode() {
        return 31 * type.hashCode() + Arrays.hashCode(contenu);
    }

    @Override
    public String toString() {
        return "DocumentALire[type=" + type + ", octets=" + contenu.length + "]";
    }
}
