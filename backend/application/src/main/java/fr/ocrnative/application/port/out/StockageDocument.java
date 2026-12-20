package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;

/**
 * Port de stockage du fichier de la pièce, nommé d'après l'identifiant du dossier.
 */
public interface StockageDocument {

    ReferenceStockage stocker(IdentifiantDossier dossier, TypeDocument type, byte[] contenu);

    void supprimer(ReferenceStockage reference);

    /**
     * Contenu de la pièce stockée.
     *
     * @throws PieceIntrouvable si le fichier n'existe plus ou ne peut pas être lu
     */
    byte[] lire(ReferenceStockage reference);
}
