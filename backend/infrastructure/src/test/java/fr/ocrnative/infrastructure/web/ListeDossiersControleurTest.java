package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Adaptateur web de la liste agent (US-10.2, #104), avec un cas d'usage simulé : contrat JSON, 400, cache. */
class ListeDossiersControleurTest {

    private static final List<ResumeDossier> DOSSIERS = List.of(
            new ResumeDossier(new NumeroDossier(2026, 4), LocalDate.of(2026, 12, 20), StatutDossier.SOUMIS,
                    Optional.empty(), Optional.empty()),
            new ResumeDossier(new NumeroDossier(2026, 3), LocalDate.of(2026, 12, 19), StatutDossier.OCR_TERMINE,
                    Optional.of(3), Optional.empty()),
            new ResumeDossier(new NumeroDossier(2026, 2), LocalDate.of(2026, 12, 19), StatutDossier.OCR_TERMINE,
                    Optional.of(0), Optional.empty()),
            new ResumeDossier(new NumeroDossier(2026, 1), LocalDate.of(2026, 12, 18), StatutDossier.OCR_ECHEC,
                    Optional.empty(), Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU)));

    private final List<Optional<StatutDossier>> filtresRecus = new ArrayList<>();
    private List<ResumeDossier> enBase = DOSSIERS;
    private final ConsulterDossiers casDUsage = statut -> {
        filtresRecus.add(statut);
        return statut.map(filtre -> enBase.stream().filter(resume -> resume.statut() == filtre).toList()).orElse(enBase);
    };

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new ListeDossiersControleur(casDUsage)).build();
    }

    @Test
    void la_liste_repond_200_avec_les_resumes_dans_l_ordre_et_null_quand_une_valeur_ne_s_applique_pas() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().json("""
                        [
                          {"numero": "OCR-2026-000004", "deposeLe": "2026-12-20", "statut": "SOUMIS",
                           "champsEnErreur": null, "causeEchec": null},
                          {"numero": "OCR-2026-000003", "deposeLe": "2026-12-19", "statut": "OCR_TERMINE",
                           "champsEnErreur": 3, "causeEchec": null},
                          {"numero": "OCR-2026-000002", "deposeLe": "2026-12-19", "statut": "OCR_TERMINE",
                           "champsEnErreur": 0, "causeEchec": null},
                          {"numero": "OCR-2026-000001", "deposeLe": "2026-12-18", "statut": "OCR_ECHEC",
                           "champsEnErreur": null, "causeEchec": "DOCUMENT_NON_RECONNU"}
                        ]""", true));
        assertThat(filtresRecus).containsExactly(Optional.empty());
    }

    @Test
    void les_valeurs_null_sont_ecrites_et_pas_omises() throws Exception {
        String corps = mockMvc().perform(get("/api/agent/dossiers")).andReturn().getResponse().getContentAsString();

        assertThat(corps).contains("\"champsEnErreur\":null", "\"causeEchec\":null");
    }

    @Test
    void le_filtre_par_statut_est_transmis_au_cas_d_usage() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers").param("statut", "OCR_ECHEC"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"numero": "OCR-2026-000001", "deposeLe": "2026-12-18", "statut": "OCR_ECHEC",
                          "champsEnErreur": null, "causeEchec": "DOCUMENT_NON_RECONNU"}]""", true));
        assertThat(filtresRecus).containsExactly(Optional.of(StatutDossier.OCR_ECHEC));
    }

    @Test
    void le_filtre_VALIDE_est_transmis_au_cas_d_usage() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers").param("statut", "VALIDE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));
        assertThat(filtresRecus).containsExactly(Optional.of(StatutDossier.VALIDE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"REJETE", "valide", "ocr_echec", " OCR_ECHEC", "OCR_ECHEC,SOUMIS", ""})
    void un_statut_inconnu_repond_400_STATUT_INCONNU_sans_appeler_le_cas_d_usage(String statut) throws Exception {
        mockMvc().perform(get("/api/agent/dossiers").param("statut", statut))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "statut", "code": "STATUT_INCONNU"}]}""", true));
        assertThat(filtresRecus).isEmpty();
    }

    @Test
    void deux_filtres_repondent_400_STATUT_INCONNU() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers").param("statut", "OCR_ECHEC", "SOUMIS"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "statut", "code": "STATUT_INCONNU"}]}""", true));
        assertThat(filtresRecus).isEmpty();
    }

    @Test
    void aucun_dossier_repond_200_avec_une_liste_vide() throws Exception {
        enBase = List.of();

        mockMvc().perform(get("/api/agent/dossiers"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void la_liste_n_est_jamais_mise_en_cache() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }
}
