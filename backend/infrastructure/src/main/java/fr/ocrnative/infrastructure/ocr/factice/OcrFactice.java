package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.AnalyseContenu;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Duration;

/**
 * Faux fournisseur OCR qui rejoue des lectures préparées.
 */
public class OcrFactice implements OcrProvider {

    public OcrFactice(FixturesOcrFactice fixtures, CasFactice casParDefaut, Duration delai, AnalyseContenu analyse) {
    }

    @Override
    public LectureOcr lire(DocumentALire document) {
        throw new UnsupportedOperationException("à écrire");
    }
}
