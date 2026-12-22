package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.application.port.out.RenduDocument;

/** Adaptateur du port {@link RenduDocument} par Apache PDFBox (#116). */
public class RenduPdfBox implements RenduDocument {

    @Override
    public byte[] premierePageEnPng(byte[] pdf) {
        return new byte[0];
    }
}
