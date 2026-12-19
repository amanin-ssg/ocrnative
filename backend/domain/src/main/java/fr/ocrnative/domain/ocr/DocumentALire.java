package fr.ocrnative.domain.ocr;

import fr.ocrnative.domain.dossier.TypeDocument;

/**
 * Document confié au fournisseur OCR : son type détecté par le contenu et son contenu.
 */
public record DocumentALire(TypeDocument type, byte[] contenu) {
}
