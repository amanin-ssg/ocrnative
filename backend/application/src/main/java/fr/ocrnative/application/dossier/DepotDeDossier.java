package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.TailleMaximale;

/**
 * Dépôt d'un dossier (US-6.1).
 */
public class DepotDeDossier implements DeposerDossier {

    public DepotDeDossier(Dossiers dossiers, StockageDocument stockage, AnalyseDocument analyse, Horloge horloge,
                          TailleMaximale tailleMaximale) {
    }

    @Override
    public ResultatDepot deposer(DemandeDepot demande) {
        throw new UnsupportedOperationException("à implémenter");
    }
}
