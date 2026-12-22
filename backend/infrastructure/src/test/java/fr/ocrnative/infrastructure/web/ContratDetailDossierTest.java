package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.DetailDossier.ChampSaisi;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrat partagé avec le front (docs/contrat-detail-dossier.json, #115 ; VALIDE et valeurs retenues, #135), rejoué tel quel : pour chaque échange,
 * le cas d'usage simulé renvoie le détail décrit par le corps (ou rien pour un 404), et la réponse doit être
 * exactement ce corps.
 */
class ContratDetailDossierTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path CONTRAT = Path.of("../../docs/contrat-detail-dossier.json");

    static List<JsonNode> echanges() {
        JsonNode contrat = JSON.readTree(CONTRAT.toFile());
        return StreamSupport.stream(contrat.get("echanges").spliterator(), false).toList();
    }

    private static Optional<String> texte(JsonNode noeud) {
        return noeud.isNull() ? Optional.empty() : Optional.of(noeud.asString());
    }

    /** Le détail que le cas d'usage doit renvoyer pour produire ce corps (partagé avec le contrat de validation). */
    static DetailDossier detail(JsonNode corps) {
        List<JsonNode> champs = StreamSupport.stream(corps.get("champs").spliterator(), false).toList();
        List<ChampSaisi> saisies = champs.stream().map(champ -> new ChampSaisi(Champ.depuisCle(champ.get("champ").asString()),
                champ.get("valeurSaisie").asString())).toList();
        Optional<ComparaisonIdentite> comparaison = corps.get("comparee").asBoolean()
                ? Optional.of(new ComparaisonIdentite(champs.stream().map(champ -> new ComparaisonChamp(
                Champ.depuisCle(champ.get("champ").asString()), champ.get("valeurSaisie").asString(),
                texte(champ.get("valeurLue")), texte(champ.get("motif")).map(MotifEcart::valueOf))).toList()))
                : Optional.empty();
        return new DetailDossier(NumeroDossier.lire(corps.get("numero").asString()).orElseThrow(),
                LocalDate.parse(corps.get("deposeLe").asString()), StatutDossier.valueOf(corps.get("statut").asString()),
                texte(corps.get("causeEchec")).map(CauseEchecOcr::valueOf),
                TypeDocument.valueOf(corps.get("typePiece").asString()), texte(corps.get("nomDUsage")), saisies,
                comparaison, texte(corps.get("valideLe")).map(valideLe -> new DetailDossier.Validation(
                Instant.parse(valideLe), champs.stream().map(ContratDetailDossierTest::valeurRetenue).toList())));
    }

    /** La saisie brute d'une correction n'est pas exposée : n'importe quelle valeur convient. */
    private static ValeurRetenue valeurRetenue(JsonNode champ) {
        OrigineValeur origine = OrigineValeur.valueOf(champ.get("origine").asString());
        String valeur = champ.get("valeurRetenue").asString();
        return new ValeurRetenue(Champ.depuisCle(champ.get("champ").asString()), origine, valeur,
                origine == OrigineValeur.CORRECTION ? Optional.of(valeur) : Optional.empty());
    }

    @ParameterizedTest(name = "{index} : {0}")
    @MethodSource("echanges")
    void chaque_echange_du_contrat_est_respecte(JsonNode echange) throws Exception {
        JsonNode corps = echange.get("corps");
        Optional<DetailDossier> renvoye = echange.get("statut").asInt() == 200 ? Optional.of(detail(corps)) : Optional.empty();
        ConsulterDossier casDUsage = numero -> renvoye.filter(detail -> detail.numero().equals(numero));

        MockMvcBuilders.standaloneSetup(new DetailDossierControleur(casDUsage)).build()
                .perform(get(echange.get("requete").asString()))
                .andExpect(status().is(echange.get("statut").asInt()))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json(JSON.writeValueAsString(corps), true));
    }
}
