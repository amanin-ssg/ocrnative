package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ConsulterDocument;
import fr.ocrnative.application.port.in.DocumentDuDossier;
import fr.ocrnative.application.port.out.PiecesDossiers;
import fr.ocrnative.application.port.out.RenduDocument;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.NumeroDossier;

/** Cas d'usage {@link ConsulterDocument} (#116). */
public class ConsultationDuDocument implements ConsulterDocument {

    public ConsultationDuDocument(PiecesDossiers pieces, StockageDocument stockage, RenduDocument rendu) {
    }

    @Override
    public DocumentDuDossier consulter(NumeroDossier numero) {
        return new DocumentDuDossier.DossierInconnu();
    }
}
