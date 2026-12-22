package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.domain.decision.Choix;
import fr.ocrnative.domain.decision.Correction;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-12.3 (#135) : lecture stricte du corps de la validation, réponses et en-têtes. */
@ExtendWith(OutputCaptureExtension.class)
class ValidationDossierControleurTest {

    private static final String CHEMIN = "/api/agent/dossiers/OCR-2026-000003/validation";

    private final List<NumeroDossier> numeros = new ArrayList<>();
    private final List<DecisionAgent> decisions = new ArrayList<>();
    private RuntimeException panne;

    private final ValiderDossier casDUsage = (numero, decision) -> {
        if (panne != null) {
            throw panne;
        }
        numeros.add(numero);
        decisions.add(decision);
        return new ResultatValidationDossier.DossierInconnu();
    };

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new ValidationDossierControleur(casDUsage))
                .setControllerAdvice(new ErreursLectureAgent()).build();
    }

    private void envoyer(String corps) throws Exception {
        mockMvc().perform(post(CHEMIN).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    @Test
    void le_corps_devient_la_decision_de_l_agent() throws Exception {
        envoyer("""
                {"champs": [
                  {"champ": "prenoms", "retenue": "SAISIE"},
                  {"champ": "lieuDeNaissance", "retenue": "CORRECTION", "correction": "  Lyon 3e (69) "},
                  {"champ": "numeroDocument", "retenue": "LECTURE"},
                  {"champ": "dateExpiration", "retenue": "CORRECTION",
                   "correction": {"jour": "3", "mois": "05", "annee": "2034"}}],
                 "controleManuelAtteste": true}""");

        assertThat(numeros).containsExactly(new NumeroDossier(2026, 3));
        assertThat(decisions).containsExactly(new DecisionAgent(Map.of(
                Champ.PRENOMS, new Choix.RetenirSaisie(),
                Champ.LIEU_DE_NAISSANCE, new Choix.Corriger(new Correction.Texte("  Lyon 3e (69) ")),
                Champ.NUMERO_DOCUMENT, new Choix.RetenirLecture(),
                Champ.DATE_EXPIRATION, new Choix.Corriger(new Correction.Date(new SaisieDate("3", "05", "2034")))),
                true));
    }

    @Test
    void une_correction_vide_est_transmise_pour_que_le_domaine_la_refuse() throws Exception {
        envoyer("""
                {"champs": [{"champ": "lieuDeNaissance", "retenue": "CORRECTION", "correction": ""}],
                 "controleManuelAtteste": false}""");

        assertThat(decisions).containsExactly(new DecisionAgent(Map.of(Champ.LIEU_DE_NAISSANCE,
                new Choix.Corriger(new Correction.Texte(""))), false));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{",
            "[]",
            "{\"champs\": []}",
            "{\"controleManuelAtteste\": false}",
            "{\"champs\": [], \"controleManuelAtteste\": \"oui\"}",
            "{\"champs\": [], \"controleManuelAtteste\": null}",
            "{\"champs\": {}, \"controleManuelAtteste\": false}",
            "{\"champs\": [], \"controleManuelAtteste\": false, \"commentaire\": \"x\"}",
            "{\"champs\": [\"prenoms\"], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"LES_DEUX\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"saisie\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"retenue\": \"SAISIE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"nomDUsage\", \"retenue\": \"SAISIE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"fichier\", \"retenue\": \"SAISIE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"controleManuelAtteste\", \"retenue\": \"SAISIE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"inconnu\", \"retenue\": \"SAISIE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"SAISIE\"}, {\"champ\": \"prenoms\", \"retenue\": \"LECTURE\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"CORRECTION\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"CORRECTION\", \"correction\": null}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"SAISIE\", \"correction\": \"Marie\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"CORRECTION\", \"correction\": 12}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"CORRECTION\", \"correction\": {\"jour\": \"1\", \"mois\": \"1\", \"annee\": \"2000\"}}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"dateExpiration\", \"retenue\": \"CORRECTION\", \"correction\": \"03/05/2034\"}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"dateExpiration\", \"retenue\": \"CORRECTION\", \"correction\": {\"jour\": 3, \"mois\": \"05\", \"annee\": \"2034\"}}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"dateExpiration\", \"retenue\": \"CORRECTION\", \"correction\": {\"jour\": \"3\", \"mois\": \"05\"}}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"dateExpiration\", \"retenue\": \"CORRECTION\", \"correction\": {\"jour\": \"3\", \"mois\": \"05\", \"annee\": \"2034\", \"heure\": \"1\"}}], \"controleManuelAtteste\": false}",
            "{\"champs\": [{\"champ\": \"prenoms\", \"retenue\": \"SAISIE\", \"note\": \"x\"}], \"controleManuelAtteste\": false}"
    })
    void un_corps_mal_forme_repond_400_sans_appeler_le_cas_d_usage(String corps, CapturedOutput journal) throws Exception {
        mockMvc().perform(post(CHEMIN).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("{\"message\": \"Requête mal formée\"}", true));

        assertThat(decisions).isEmpty();
        assertThat(journal.getAll()).doesNotContain("Marie", "03/05/2034", "LES_DEUX");
    }

    @Test
    void un_numero_mal_forme_repond_404_sans_appeler_le_cas_d_usage() throws Exception {
        mockMvc().perform(post("/api/agent/dossiers/OCR-26-3/validation").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"champs\": [], \"controleManuelAtteste\": false}"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("{\"erreurs\": [{\"champ\": \"numero\", \"code\": \"DOSSIER_INCONNU\"}]}", true));

        assertThat(decisions).isEmpty();
    }

    @Test
    void une_panne_repond_500_generique_sans_valeur_dans_le_journal(CapturedOutput journal) throws Exception {
        panne = new IllegalStateException("valeur Lyon 3e (69) en base");

        mockMvc().perform(post(CHEMIN).contentType(MediaType.APPLICATION_JSON).content("""
                        {"champs": [{"champ": "lieuDeNaissance", "retenue": "CORRECTION", "correction": "Lyon 3e (69)"}],
                         "controleManuelAtteste": false}"""))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("{\"message\": \"Erreur interne, réessayez plus tard\"}", true));

        assertThat(journal.getAll()).contains("OCR-2026-000003", "IllegalStateException").doesNotContain("Lyon");
    }
}
