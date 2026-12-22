package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrat partagé avec le front (docs/contrat-validation-dossier.json, #135), rejoué tel quel : pour chaque échange,
 * le cas d'usage simulé renvoie le résultat décrit par la réponse attendue, et la réponse doit être exactement ce
 * corps. Un corps mal formé n'atteint pas le cas d'usage.
 */
class ContratValidationDossierTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path CONTRAT = Path.of("../../docs/contrat-validation-dossier.json");

    static List<JsonNode> echanges() {
        JsonNode contrat = JSON.readTree(CONTRAT.toFile());
        return StreamSupport.stream(contrat.get("echanges").spliterator(), false).toList();
    }

    /** Le résultat que le cas d'usage doit renvoyer pour produire cette réponse ; null pour un corps mal formé. */
    private static ResultatValidationDossier resultat(int statut, JsonNode corps) {
        return switch (statut) {
            case 200 -> new ResultatValidationDossier.Validee(ContratDetailDossierTest.detail(corps));
            case 404 -> new ResultatValidationDossier.DossierInconnu();
            case 409 -> new ResultatValidationDossier.NonValidable(
                    CodeErreur.valueOf(corps.get("erreurs").get(0).get("code").asString()));
            default -> corps.has("erreurs")
                    ? new ResultatValidationDossier.Refusee(StreamSupport.stream(corps.get("erreurs").spliterator(), false)
                    .map(erreur -> new ErreurDeSaisie(Champ.depuisCle(erreur.get("champ").asString()),
                            CodeErreur.valueOf(erreur.get("code").asString()))).toList())
                    : null;
        };
    }

    @ParameterizedTest(name = "{index} : {0}")
    @MethodSource("echanges")
    void chaque_echange_du_contrat_est_respecte(JsonNode echange) throws Exception {
        int statut = echange.get("statut").asInt();
        JsonNode corps = echange.get("corps");
        ResultatValidationDossier attendu = resultat(statut, corps);
        List<NumeroDossier> appels = new ArrayList<>();
        ValiderDossier casDUsage = (numero, decision) -> {
            appels.add(numero);
            return attendu;
        };

        MockMvcBuilders.standaloneSetup(new ValidationDossierControleur(casDUsage)).build()
                .perform(post(echange.get("requete").asString()).contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(echange.get("corpsRequete"))))
                .andExpect(status().is(statut))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json(JSON.writeValueAsString(corps), true));

        assertThat(appels).hasSize(attendu == null ? 0 : 1);
    }
}
