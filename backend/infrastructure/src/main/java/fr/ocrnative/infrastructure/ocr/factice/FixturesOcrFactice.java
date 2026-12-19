package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.domain.ocr.LectureOcr;

import java.util.Map;

/**
 * Les 4 lectures préparées et la table des empreintes SHA-256 des images de démo.
 */
public record FixturesOcrFactice(Map<CasFactice, LectureOcr> lectures, Map<String, CasFactice> casParEmpreinte) {

    /** Charge les fixtures depuis un répertoire du classpath, par exemple {@code ocr-factice}. */
    public static FixturesOcrFactice charger(String repertoire) {
        throw new UnsupportedOperationException("à écrire");
    }
}
