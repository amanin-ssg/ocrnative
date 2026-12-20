package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.PieceVerifiee;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TailleMaximale;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Dépôt d'un dossier (US-6.1) : l'identité et la pièce sont vérifiées ensemble, et rien n'est réservé ni stocké
 * si une règle échoue. Si l'enregistrement échoue après le stockage, le fichier est supprimé (pas de fichier orphelin).
 */
public class DepotDeDossier implements DeposerDossier {

    private final Dossiers dossiers;
    private final StockageDocument stockage;
    private final AnalyseDocument analyse;
    private final Horloge horloge;
    private final TailleMaximale tailleMaximale;

    public DepotDeDossier(Dossiers dossiers, StockageDocument stockage, AnalyseDocument analyse, Horloge horloge,
                          TailleMaximale tailleMaximale) {
        this.dossiers = Objects.requireNonNull(dossiers, "dossiers");
        this.stockage = Objects.requireNonNull(stockage, "stockage");
        this.analyse = Objects.requireNonNull(analyse, "analyse");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
        this.tailleMaximale = Objects.requireNonNull(tailleMaximale, "tailleMaximale");
    }

    @Override
    public ResultatDepot deposer(DemandeDepot demande) {
        Instant maintenant = horloge.maintenant();
        ResultatValidation identite = IdentiteDeclaree.valider(demande.identite(), () -> maintenant);
        PieceVerifiee.Verification piece = PieceVerifiee.verifier(demande.fichier(), analyse, tailleMaximale);

        List<ErreurDeSaisie> erreurs = new ArrayList<>();
        if (identite instanceof ResultatValidation.Invalide invalide) {
            erreurs.addAll(invalide.erreurs());
        }
        if (piece instanceof PieceVerifiee.Verification.Refusee refusee) {
            erreurs.add(new ErreurDeSaisie(Champ.FICHIER, refusee.code()));
        }
        if (!erreurs.isEmpty()) {
            return new ResultatDepot.Refuse(erreurs);
        }

        IdentiteDeclaree identiteValide = ((ResultatValidation.Valide) identite).identite();
        PieceVerifiee pieceConforme = ((PieceVerifiee.Verification.Conforme) piece).piece();
        return new ResultatDepot.Depose(creer(identiteValide, pieceConforme, demande.fichier(), maintenant));
    }

    private NumeroDossier creer(IdentiteDeclaree identite, PieceVerifiee piece, byte[] contenu, Instant maintenant) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        NumeroDossier numero = dossiers.prochainNumero(Horloge.jourDe(maintenant).getYear());
        ReferenceStockage reference = stockage.stocker(id, piece.type(), contenu);
        PieceJointe pieceStockee = piece.stockeeSous(reference);
        try {
            dossiers.enregistrer(Dossier.soumettre(id, numero, maintenant, identite, pieceStockee));
        } catch (RuntimeException echec) {
            supprimerSansMasquer(reference, echec);
            throw echec;
        }
        return numero;
    }

    /** La suppression du fichier ne doit pas masquer l'échec d'enregistrement, qui est l'erreur à remonter. */
    private void supprimerSansMasquer(ReferenceStockage reference, RuntimeException echec) {
        try {
            stockage.supprimer(reference);
        } catch (RuntimeException echecSuppression) {
            echec.addSuppressed(echecSuppression);
        }
    }
}
