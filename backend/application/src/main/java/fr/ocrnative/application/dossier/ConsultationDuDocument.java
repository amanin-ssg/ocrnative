package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ConsulterDocument;
import fr.ocrnative.application.port.in.DocumentDuDossier;
import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.application.port.out.PieceStockee;
import fr.ocrnative.application.port.out.PiecesDossiers;
import fr.ocrnative.application.port.out.RenduDocument;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.Objects;
import java.util.Optional;

/**
 * Cas d'usage {@link ConsulterDocument} (#116) : l'agent reçoit toujours une image. Une image déposée est renvoyée
 * telle quelle ; un PDF (une seule page, garanti au dépôt) est rendu en PNG par le port de rendu.
 */
public class ConsultationDuDocument implements ConsulterDocument {

    private final PiecesDossiers pieces;
    private final StockageDocument stockage;
    private final RenduDocument rendu;

    public ConsultationDuDocument(PiecesDossiers pieces, StockageDocument stockage, RenduDocument rendu) {
        this.pieces = Objects.requireNonNull(pieces, "pieces");
        this.stockage = Objects.requireNonNull(stockage, "stockage");
        this.rendu = Objects.requireNonNull(rendu, "rendu");
    }

    @Override
    public DocumentDuDossier consulter(NumeroDossier numero) {
        Objects.requireNonNull(numero, "numero");
        Optional<PieceStockee> piece = pieces.piece(numero);
        if (piece.isEmpty()) {
            return new DocumentDuDossier.DossierInconnu();
        }
        byte[] contenu;
        try {
            contenu = stockage.lire(piece.get().reference());
        } catch (PieceIntrouvable introuvable) {
            return new DocumentDuDossier.PieceIntrouvable();
        }
        return switch (piece.get().type()) {
            case JPEG, PNG -> new DocumentDuDossier.Image(piece.get().type(), contenu);
            case PDF -> new DocumentDuDossier.Image(TypeDocument.PNG, rendu.premierePageEnPng(contenu));
        };
    }
}
