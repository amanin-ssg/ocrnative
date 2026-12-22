package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DocumentDuDossier;
import fr.ocrnative.application.port.out.PiecesDossiers;
import fr.ocrnative.application.port.out.PieceStockee;
import fr.ocrnative.application.port.out.RenduDocument;
import fr.ocrnative.application.port.out.RenduImpossible;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-11.3 (#116) : l'agent obtient toujours une image du document, ou la raison de son absence. */
class ConsultationDuDocumentTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    private static final byte[] RENDU = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};

    private final Map<NumeroDossier, PieceStockee> pieces = new HashMap<>();
    private final PiecesDossiers details = numero -> Optional.ofNullable(pieces.get(numero));
    private final StockageEnMemoire stockage = new StockageEnMemoire();
    private final List<byte[]> pdfRendus = new ArrayList<>();
    private RenduDocument rendu = pdf -> {
        pdfRendus.add(pdf);
        return RENDU.clone();
    };

    private ConsultationDuDocument consultation() {
        return new ConsultationDuDocument(details, stockage, rendu);
    }

    private byte[] deposer(TypeDocument type, byte[] contenu) {
        ReferenceStockage reference = stockage.stocker(IdentifiantDossier.nouveau(), type, contenu);
        pieces.put(NUMERO, new PieceStockee(type, reference));
        return contenu;
    }

    @ParameterizedTest
    @EnumSource(value = TypeDocument.class, names = {"JPEG", "PNG"})
    void une_image_deposee_est_renvoyee_telle_quelle_avec_son_type(TypeDocument type) {
        byte[] depose = deposer(type, new byte[]{1, 2, 3, 4});

        DocumentDuDossier document = consultation().consulter(NUMERO);

        assertThat(document).isInstanceOfSatisfying(DocumentDuDossier.Image.class, image -> {
            assertThat(image.type()).isEqualTo(type);
            assertThat(image.octets()).isEqualTo(depose);
        });
        assertThat(pdfRendus).isEmpty();
    }

    @Test
    void un_pdf_est_rendu_en_png() {
        byte[] pdf = deposer(TypeDocument.PDF, "%PDF-1.7 une page".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

        DocumentDuDossier document = consultation().consulter(NUMERO);

        assertThat(document).isInstanceOfSatisfying(DocumentDuDossier.Image.class, image -> {
            assertThat(image.type()).isEqualTo(TypeDocument.PNG);
            assertThat(image.octets()).isEqualTo(RENDU);
        });
        assertThat(pdfRendus).singleElement().isEqualTo(pdf);
    }

    @Test
    void un_numero_inconnu_donne_dossier_inconnu() {
        assertThat(consultation().consulter(NUMERO)).isEqualTo(new DocumentDuDossier.DossierInconnu());
    }

    @Test
    void un_fichier_absent_du_stockage_donne_piece_introuvable() {
        pieces.put(NUMERO, new PieceStockee(TypeDocument.PNG, new ReferenceStockage("disparu")));

        assertThat(consultation().consulter(NUMERO)).isEqualTo(new DocumentDuDossier.PieceIntrouvable());
    }

    @Test
    void un_pdf_qui_ne_peut_pas_etre_rendu_leve_rendu_impossible() {
        deposer(TypeDocument.PDF, new byte[]{'%', 'P', 'D', 'F', '-'});
        rendu = pdf -> {
            throw new RenduImpossible("rendu impossible", null);
        };

        assertThatThrownBy(() -> consultation().consulter(NUMERO)).isInstanceOf(RenduImpossible.class);
    }

    @Test
    void le_numero_et_les_ports_sont_obligatoires() {
        assertThatThrownBy(() -> consultation().consulter(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConsultationDuDocument(null, stockage, rendu)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConsultationDuDocument(details, null, rendu)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConsultationDuDocument(details, stockage, null)).isInstanceOf(NullPointerException.class);
    }
}
