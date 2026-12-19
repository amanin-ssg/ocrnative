package fr.ocrnative.infrastructure.stockage;

import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;

import java.nio.file.Path;

public class StockageDisque implements StockageDocument {

    public StockageDisque(Path repertoire) {
    }

    @Override
    public ReferenceStockage stocker(IdentifiantDossier dossier, TypeDocument type, byte[] contenu) {
        throw new UnsupportedOperationException("à implémenter");
    }

    @Override
    public void supprimer(ReferenceStockage reference) {
        throw new UnsupportedOperationException("à implémenter");
    }
}
