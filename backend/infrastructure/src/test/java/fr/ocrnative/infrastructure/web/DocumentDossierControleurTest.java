package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDocument;
import fr.ocrnative.application.port.in.DocumentDuDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Adaptateur web de l'image du document (US-11.3, #116), avec un cas d'usage simulé : type, en-têtes, erreurs. */
@ExtendWith(OutputCaptureExtension.class)
class DocumentDossierControleurTest {

    private static final byte[] OCTETS = {(byte) 0x89, 'P', 'N', 'G', 1, 2};

    private final List<NumeroDossier> demandes = new ArrayList<>();
    private DocumentDuDossier resultat = new DocumentDuDossier.Image(TypeDocument.PNG, OCTETS);
    private ConsulterDocument casDUsage = numero -> {
        demandes.add(numero);
        return resultat;
    };

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new DocumentDossierControleur(casDUsage))
                .setControllerAdvice(new ErreursLectureAgent()).build();
    }

    @Test
    void une_image_png_repond_200_avec_ses_octets_et_les_en_tetes_de_securite() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", "inline"))
                .andExpect(content().bytes(OCTETS));
        assertThat(demandes).containsExactly(new NumeroDossier(2026, 3));
    }

    @Test
    void une_image_jpeg_repond_image_jpeg() throws Exception {
        resultat = new DocumentDuDossier.Image(TypeDocument.JPEG, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"));
    }

    @Test
    void un_dossier_inconnu_repond_404_DOSSIER_INCONNU_no_store() throws Exception {
        resultat = new DocumentDuDossier.DossierInconnu();

        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000999/document"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "numero", "code": "DOSSIER_INCONNU"}]}""", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"OCR-26-3", "ocr-2026-000003"})
    void un_numero_mal_forme_repond_404_DOSSIER_INCONNU_sans_appeler_le_cas_d_usage(String numero) throws Exception {
        mockMvc().perform(get("/api/agent/dossiers/{numero}/document", numero))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "numero", "code": "DOSSIER_INCONNU"}]}""", true));
        assertThat(demandes).isEmpty();
    }

    @Test
    void une_piece_introuvable_repond_404_PIECE_INTROUVABLE_no_store() throws Exception {
        resultat = new DocumentDuDossier.PieceIntrouvable();

        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "document", "code": "PIECE_INTROUVABLE"}]}""", true));
    }

    @Test
    void un_rendu_impossible_repond_500_sans_detail_ni_valeur_dans_les_journaux(CapturedOutput journaux) throws Exception {
        casDUsage = numero -> {
            throw new fr.ocrnative.application.port.out.RenduImpossible("Dupont AB12CD345", null);
        };

        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document"))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"message": "Erreur interne, réessayez plus tard"}""", true));
        assertThat(journaux.getAll()).contains("RenduImpossible", "OCR-2026-000003")
                .doesNotContain("Dupont", "AB12CD345");
    }

    /** L'adaptateur du front demande une image : les erreurs restent du JSON lisible, pas un 406. */
    @Test
    void avec_un_accept_d_image_les_erreurs_restent_en_json(CapturedOutput journaux) throws Exception {
        String accept = "image/png, image/jpeg";
        resultat = new DocumentDuDossier.PieceIntrouvable();
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document").header("Accept", accept))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "document", "code": "PIECE_INTROUVABLE"}]}""", true));

        resultat = new DocumentDuDossier.DossierInconnu();
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000999/document").header("Accept", accept))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "numero", "code": "DOSSIER_INCONNU"}]}""", true));

        casDUsage = numero -> {
            throw new IllegalStateException("panne");
        };
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003/document").header("Accept", accept))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"message": "Erreur interne, réessayez plus tard"}""", true));
        assertThat(journaux.getAll()).doesNotContain("HttpMediaTypeNotAcceptableException");
    }
}
