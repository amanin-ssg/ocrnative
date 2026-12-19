package fr.ocrnative.domain.dossier;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmpreinteTest {

    @Test
    void l_empreinte_est_le_sha256_hexadecimal_du_contenu() {
        assertThat(Empreinte.de(new byte[0]).sha256())
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    }

    @Test
    void une_empreinte_qui_n_est_pas_un_sha256_hexadecimal_est_refusee() {
        assertThatThrownBy(() -> new Empreinte("abc")).isInstanceOf(IllegalArgumentException.class);
    }
}
