package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Adaptateur web seul, avec un cas d'usage simulé : statuts, corps, en-tête Location, parties manquantes.
 */
class DepotDossierControleurTest {

    private static final String IDENTITE = """
            {"nomDeNaissance": " Dupont ", "nomDUsage": "", "prenoms": "Marie, Louise",
             "dateDeNaissance": {"jour": "14", "mois": "7", "annee": "1990"},
             "lieuDeNaissance": "Lyon (69)", "numeroDocument": "ab12 cd345",
             "dateExpiration": {"jour": "03", "mois": "05", "annee": "2033"}}""";
    private static final byte[] FICHIER = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2};

    private final AtomicReference<DemandeDepot> demandeRecue = new AtomicReference<>();
    private DeposerDossier casDUsage = demande -> {
        demandeRecue.set(demande);
        return new ResultatDepot.Depose(new NumeroDossier(2026, 42));
    };

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new DepotDossierControleur(demande -> casDUsage.deposer(demande)))
                .setControllerAdvice(new ErreursDepotDossier())
                .build();
    }

    private static MockMultipartHttpServletRequestBuilder depot() {
        return multipart("/api/dossiers");
    }

    private static MockMultipartFile identite(String json) {
        return new MockMultipartFile("identite", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartFile fichier(byte[] contenu) {
        return new MockMultipartFile("fichier", "../../etc/passwd.jpg", "image/jpeg", contenu);
    }

    @Test
    void un_depot_accepte_repond_201_avec_le_numero_et_son_adresse() throws Exception {
        mockMvc().perform(depot().file(identite(IDENTITE)).file(fichier(FICHIER)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/dossiers/OCR-2026-000042"))
                .andExpect(content().json("""
                        {"numero": "OCR-2026-000042"}""", true));
    }

    @Test
    void la_saisie_brute_et_le_contenu_du_fichier_sont_transmis_tels_quels_au_cas_d_usage() throws Exception {
        mockMvc().perform(depot().file(identite(IDENTITE)).file(fichier(FICHIER)));

        assertThat(demandeRecue.get().identite()).isEqualTo(new SaisieIdentite(" Dupont ", "", "Marie, Louise",
                new SaisieDate("14", "7", "1990"), "Lyon (69)", "ab12 cd345", new SaisieDate("03", "05", "2033")));
        assertThat(demandeRecue.get().fichier()).isEqualTo(FICHIER);
    }

    @Test
    void sans_partie_fichier_le_cas_d_usage_recoit_un_fichier_absent() throws Exception {
        mockMvc().perform(depot().file(identite(IDENTITE)));

        assertThat(demandeRecue.get().fichier()).isNull();
    }

    @Test
    void sans_partie_identite_le_cas_d_usage_recoit_une_saisie_vide() throws Exception {
        mockMvc().perform(depot().file(fichier(FICHIER)));

        assertThat(demandeRecue.get().identite())
                .isEqualTo(new SaisieIdentite(null, null, null, null, null, null, null));
    }

    @Test
    void un_depot_refuse_repond_400_avec_toutes_les_erreurs() throws Exception {
        casDUsage = demande -> new ResultatDepot.Refuse(List.of(
                new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.OBLIGATOIRE),
                new ErreurDeSaisie(Champ.FICHIER, CodeErreur.PDF_PLUSIEURS_PAGES)));

        mockMvc().perform(depot().file(identite(IDENTITE)).file(fichier(FICHIER)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "prenoms", "code": "OBLIGATOIRE"},
                                     {"champ": "fichier", "code": "PDF_PLUSIEURS_PAGES"}]}""", true));
    }

    @Test
    void un_fichier_trop_lourd_refuse_par_le_domaine_repond_413() throws Exception {
        casDUsage = demande -> new ResultatDepot.Refuse(List.of(new ErreurDeSaisie(Champ.FICHIER, CodeErreur.FICHIER_TROP_LOURD)));

        mockMvc().perform(depot().file(identite(IDENTITE)).file(fichier(FICHIER)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "fichier", "code": "FICHIER_TROP_LOURD"}]}""", true));
    }

    @Test
    void une_identite_qui_n_est_pas_du_json_repond_400_sans_detail_technique() throws Exception {
        mockMvc().perform(depot().file(identite("pas du json")).file(fichier(FICHIER)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"message": "Requête mal formée"}""", true));
    }

    @Test
    void une_panne_repond_500_avec_un_corps_generique() throws Exception {
        casDUsage = demande -> {
            throw new IllegalStateException("Failing row contains (Dupont, Marie, …)");
        };

        mockMvc().perform(depot().file(identite(IDENTITE)).file(fichier(FICHIER)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"message": "Erreur interne, réessayez plus tard"}""", true));
    }
}
