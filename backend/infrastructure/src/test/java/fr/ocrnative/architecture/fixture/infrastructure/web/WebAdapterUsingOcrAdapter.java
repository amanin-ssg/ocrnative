package fr.ocrnative.architecture.fixture.infrastructure.web;

import fr.ocrnative.architecture.fixture.infrastructure.ocr.factice.OcrAdapter;

/** Fautif : une classe hors du paquet OCR qui connaît l'adaptateur au lieu du port. */
public class WebAdapterUsingOcrAdapter {

    private final OcrAdapter ocr = new OcrAdapter();
}
