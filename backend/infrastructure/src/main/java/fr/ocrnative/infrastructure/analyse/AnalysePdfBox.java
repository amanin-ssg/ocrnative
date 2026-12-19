package fr.ocrnative.infrastructure.analyse;

import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.domain.dossier.AnalyseFichier;
import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.Optional;

public class AnalysePdfBox implements AnalyseDocument {

    @Override
    public Optional<TypeDocument> detecterType(byte[] contenu) {
        throw new UnsupportedOperationException("à implémenter");
    }

    @Override
    public AnalyseFichier analyser(byte[] contenu, TypeDocument type) {
        throw new UnsupportedOperationException("à implémenter");
    }
}
