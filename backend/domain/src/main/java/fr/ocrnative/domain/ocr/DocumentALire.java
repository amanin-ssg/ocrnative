package fr.ocrnative.domain.ocr;

import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.Objects;

/**
 * Document confié au fournisseur OCR : son type détecté par le contenu et son contenu.
 *
 * @apiNote le contenu (jusqu'à 10 Mo) n'est pas copié : ni l'appelant ni le fournisseur ne doivent le modifier.
 * Il peut être vide ou corrompu : le fournisseur répond alors par un échec, sans exception.
 */
public record DocumentALire(TypeDocument type, byte[] contenu) {

    public DocumentALire {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(contenu, "contenu");
    }
}
