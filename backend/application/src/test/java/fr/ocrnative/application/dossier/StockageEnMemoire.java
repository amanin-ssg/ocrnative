package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.HashMap;
import java.util.Map;

/** Faux du port StockageDocument. */
class StockageEnMemoire implements StockageDocument {

    final Map<ReferenceStockage, byte[]> fichiers = new HashMap<>();

    @Override
    public ReferenceStockage stocker(IdentifiantDossier dossier, TypeDocument type, byte[] contenu) {
        ReferenceStockage reference = new ReferenceStockage(dossier.valeur().toString());
        fichiers.put(reference, contenu);
        return reference;
    }

    @Override
    public void supprimer(ReferenceStockage reference) {
        fichiers.remove(reference);
    }

    @Override
    public byte[] lire(ReferenceStockage reference) {
        byte[] contenu = fichiers.get(reference);
        if (contenu == null) {
            throw new PieceIntrouvable("Pièce absente : " + reference.valeur(), null);
        }
        return contenu.clone();
    }
}
