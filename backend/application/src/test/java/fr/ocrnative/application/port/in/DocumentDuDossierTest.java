package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.TypeDocument;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-11.3 (#116) : invariants de l'image renvoyée à l'agent. */
class DocumentDuDossierTest {

    @Test
    void une_image_est_en_jpeg_ou_en_png_jamais_en_pdf() {
        assertThatIllegalArgumentException().isThrownBy(() -> new DocumentDuDossier.Image(TypeDocument.PDF, new byte[]{1}));
    }

    @Test
    void une_image_n_est_pas_vide() {
        assertThatIllegalArgumentException().isThrownBy(() -> new DocumentDuDossier.Image(TypeDocument.PNG, new byte[0]));
        assertThatThrownBy(() -> new DocumentDuDossier.Image(TypeDocument.PNG, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DocumentDuDossier.Image(null, new byte[]{1})).isInstanceOf(NullPointerException.class);
    }

    @Test
    void les_octets_sont_copies() {
        byte[] octets = {1, 2, 3};
        DocumentDuDossier.Image image = new DocumentDuDossier.Image(TypeDocument.PNG, octets);

        octets[0] = 9;
        image.octets()[1] = 9;

        assertThat(image.octets()).containsExactly(1, 2, 3);
    }

    @Test
    void la_representation_texte_ne_montre_pas_le_contenu() {
        assertThat(new DocumentDuDossier.Image(TypeDocument.JPEG, new byte[]{1, 2, 3}).toString())
                .isEqualTo("Image[JPEG, 3 octets]");
    }
}
