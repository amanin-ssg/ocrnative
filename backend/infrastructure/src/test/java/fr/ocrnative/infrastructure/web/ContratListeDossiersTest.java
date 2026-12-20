package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrat partagé avec le front (docs/contrat-liste-dossiers.json, #104), rejoué tel quel : pour chaque échange,
 * le cas d'usage simulé renvoie les résumés attendus, et la réponse doit être exactement le corps du contrat.
 */
class ContratListeDossiersTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path CONTRAT = Path.of("../../docs/contrat-liste-dossiers.json");

    static List<JsonNode> echanges() {
        JsonNode contrat = JSON.readTree(CONTRAT.toFile());
        return StreamSupport.stream(contrat.get("echanges").spliterator(), false).toList();
    }

    /** Le résumé que le cas d'usage doit renvoyer pour produire cet élément du corps. */
    private static ResumeDossier resume(JsonNode element) {
        String[] numero = element.get("numero").asString().split("-");
        StatutDossier statut = StatutDossier.valueOf(element.get("statut").asString());
        JsonNode erreurs = element.get("champsEnErreur");
        JsonNode cause = element.get("causeEchec");
        return new ResumeDossier(new NumeroDossier(Integer.parseInt(numero[1]), Integer.parseInt(numero[2])),
                LocalDate.parse(element.get("deposeLe").asString()), statut,
                erreurs.isNull() ? Optional.empty() : Optional.of(erreurs.asInt()),
                cause.isNull() ? Optional.empty() : Optional.of(CauseEchecOcr.valueOf(cause.asString())));
    }

    @ParameterizedTest(name = "{index} : {0}")
    @MethodSource("echanges")
    void chaque_echange_du_contrat_est_respecte(JsonNode echange) throws Exception {
        JsonNode corps = echange.get("corps");
        List<ResumeDossier> renvoyes = corps.isArray()
                ? StreamSupport.stream(corps.spliterator(), false).map(ContratListeDossiersTest::resume).toList()
                : List.of();
        List<Optional<StatutDossier>> filtresRecus = new ArrayList<>();
        ConsulterDossiers casDUsage = statut -> {
            filtresRecus.add(statut);
            return renvoyes;
        };

        MockMvcBuilders.standaloneSetup(new ListeDossiersControleur(casDUsage)).build()
                .perform(get(echange.get("requete").asString()))
                .andExpect(status().is(echange.get("statut").asInt()))
                .andExpect(content().json(JSON.writeValueAsString(corps), true));

        if (echange.get("statut").asInt() == 200) {
            assertThat(filtresRecus).singleElement().satisfies(filtre -> assertThat(renvoyes)
                    .allSatisfy(resume -> filtre.ifPresent(statut -> assertThat(resume.statut()).isEqualTo(statut))));
        } else {
            assertThat(filtresRecus).isEmpty();
        }
    }
}
