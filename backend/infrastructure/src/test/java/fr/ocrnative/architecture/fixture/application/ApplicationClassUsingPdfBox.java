package fr.ocrnative.architecture.fixture.application;

import org.apache.pdfbox.pdmodel.PDDocument;

/** Fixture fautive : l'application connaît la bibliothèque PDF au lieu du port de rendu. */
public class ApplicationClassUsingPdfBox {

    public int pages(PDDocument document) {
        return document.getNumberOfPages();
    }
}
