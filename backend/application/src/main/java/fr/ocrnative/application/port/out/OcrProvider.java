package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

/**
 * Port sortant vers le fournisseur de lecture automatique (OCR).
 */
public interface OcrProvider {

    LectureOcr lire(DocumentALire document);
}
