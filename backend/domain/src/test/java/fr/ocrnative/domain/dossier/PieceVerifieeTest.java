package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PieceVerifieeTest {

    /** Analyse simulée qui compte ses appels. */
    private static final class AnalyseEspion implements AnalyseContenu {
        private final Optional<TypeDocument> type;
        private final AnalyseFichier analyse;
        int detections;
        int analyses;

        AnalyseEspion(Optional<TypeDocument> type, AnalyseFichier analyse) {
            this.type = type;
            this.analyse = analyse;
        }

        @Override
        public Optional<TypeDocument> detecterType(byte[] contenu) {
            detections++;
            return type;
        }

        @Override
        public AnalyseFichier analyser(byte[] contenu, TypeDocument typeDetecte) {
            analyses++;
            return analyse;
        }
    }

    private final AnalyseEspion jpegLisible = new AnalyseEspion(Optional.of(TypeDocument.JPEG), new AnalyseFichier(true, 1));

    @Test
    void une_piece_conforme_porte_son_type_sa_taille_ses_pages_et_son_empreinte_sha256() {
        byte[] contenu = "abc".getBytes(StandardCharsets.US_ASCII);

        PieceVerifiee.Verification verification = PieceVerifiee.verifier(contenu, jpegLisible, TailleMaximale.PAR_DEFAUT);

        assertThat(verification).isEqualTo(new PieceVerifiee.Verification.Conforme(new PieceVerifiee(TypeDocument.JPEG, 3, 1,
                new Empreinte("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))));
    }

    @Test
    void un_fichier_absent_ou_vide_n_est_ni_type_ni_analyse() {
        PieceVerifiee.verifier(null, jpegLisible, TailleMaximale.PAR_DEFAUT);
        PieceVerifiee.verifier(new byte[0], jpegLisible, TailleMaximale.PAR_DEFAUT);

        assertThat(jpegLisible.detections).isZero();
        assertThat(jpegLisible.analyses).isZero();
    }

    @Test
    void un_fichier_trop_lourd_n_est_pas_analyse_en_entier() {
        PieceVerifiee.Verification verification = PieceVerifiee.verifier(new byte[11], jpegLisible, new TailleMaximale(10));

        assertThat(verification).isEqualTo(new PieceVerifiee.Verification.Refusee(CodeErreur.FICHIER_TROP_LOURD));
        assertThat(jpegLisible.detections).isEqualTo(1);
        assertThat(jpegLisible.analyses).isZero();
    }

    @Test
    void un_fichier_au_format_refuse_n_est_pas_analyse_en_entier() {
        AnalyseEspion inconnu = new AnalyseEspion(Optional.empty(), new AnalyseFichier(true, 1));

        PieceVerifiee.verifier(new byte[5], inconnu, TailleMaximale.PAR_DEFAUT);

        assertThat(inconnu.analyses).isZero();
    }

    @Test
    void la_piece_stockee_garde_ses_metadonnees_et_recoit_sa_reference() {
        PieceVerifiee piece = new PieceVerifiee(TypeDocument.PDF, 1000, 1, new Empreinte("e".repeat(64)));

        PieceJointe stockee = piece.stockeeSous(new ReferenceStockage("0b0e…"));

        assertThat(stockee).isEqualTo(new PieceJointe(TypeDocument.PDF, 1000, 1, new Empreinte("e".repeat(64)),
                new ReferenceStockage("0b0e…")));
    }

    @Test
    void une_piece_jointe_reconstituee_a_une_taille_et_au_moins_une_page() {
        Empreinte empreinte = new Empreinte("e".repeat(64));
        ReferenceStockage reference = new ReferenceStockage("ref");

        assertThatThrownBy(() -> new PieceJointe(TypeDocument.PNG, 0, 1, empreinte, reference))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PieceJointe(TypeDocument.PNG, 10, 0, empreinte, reference))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
