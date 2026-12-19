package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class PieceVerifieeTest {

    private static final AnalyseFichier JPEG_LISIBLE = new AnalyseFichier(Optional.of(TypeDocument.JPEG), true, 1);

    @Test
    void une_piece_conforme_porte_son_type_sa_taille_ses_pages_et_son_empreinte_sha256() {
        byte[] contenu = "abc".getBytes(StandardCharsets.US_ASCII);

        PieceVerifiee.Verification verification = PieceVerifiee.verifier(contenu, octets -> JPEG_LISIBLE, TailleMaximale.PAR_DEFAUT);

        assertThat(verification).isEqualTo(new PieceVerifiee.Verification.Conforme(new PieceVerifiee(TypeDocument.JPEG, 3, 1,
                new Empreinte("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))));
    }

    @Test
    void un_fichier_absent_ou_vide_n_est_pas_analyse() {
        AtomicBoolean analyse = new AtomicBoolean();

        PieceVerifiee.verifier(null, octets -> { analyse.set(true); return JPEG_LISIBLE; }, TailleMaximale.PAR_DEFAUT);
        PieceVerifiee.verifier(new byte[0], octets -> { analyse.set(true); return JPEG_LISIBLE; }, TailleMaximale.PAR_DEFAUT);

        assertThat(analyse).isFalse();
    }

    @Test
    void la_taille_maximale_est_configurable() {
        PieceVerifiee.Verification verification = PieceVerifiee.verifier(new byte[11], octets -> JPEG_LISIBLE, new TailleMaximale(10));

        assertThat(verification).isEqualTo(new PieceVerifiee.Verification.Refusee(CodeErreur.FICHIER_TROP_LOURD));
    }

    @Test
    void la_piece_stockee_garde_ses_metadonnees_et_recoit_sa_reference() {
        PieceVerifiee piece = new PieceVerifiee(TypeDocument.PDF, 1000, 1, new Empreinte("e".repeat(64)));

        PieceJointe stockee = piece.stockeeSous(new ReferenceStockage("0b0e…"));

        assertThat(stockee).isEqualTo(new PieceJointe(TypeDocument.PDF, 1000, 1, new Empreinte("e".repeat(64)),
                new ReferenceStockage("0b0e…")));
    }
}
