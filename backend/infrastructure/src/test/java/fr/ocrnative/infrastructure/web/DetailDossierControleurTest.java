package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.DetailDossier.ChampSaisi;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Adaptateur web du détail (US-11.2, #115), avec un cas d'usage simulé : JSON, 404, cache, panne, journaux. */
@ExtendWith(OutputCaptureExtension.class)
class DetailDossierControleurTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    private static final List<ChampSaisi> SAISIES = List.of(
            new ChampSaisi(Champ.NOM_DE_NAISSANCE, "Dupont"),
            new ChampSaisi(Champ.PRENOMS, "Marie, Louise"),
            new ChampSaisi(Champ.DATE_DE_NAISSANCE, "14/07/1990"),
            new ChampSaisi(Champ.LIEU_DE_NAISSANCE, "Lyon (69)"),
            new ChampSaisi(Champ.NUMERO_DOCUMENT, "AB12CD345"),
            new ChampSaisi(Champ.DATE_EXPIRATION, "03/05/2033"));
    private static final ComparaisonIdentite FIGEE = new ComparaisonIdentite(List.of(
            new ComparaisonChamp(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"), Optional.empty()),
            // valeur saisie figée à la comparaison, différente de la saisie du dossier : c'est elle qui est rendue
            new ComparaisonChamp(Champ.PRENOMS, "MARIE LOUISE", Optional.of("MARIE"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 07 1990"), Optional.empty()),
            new ComparaisonChamp(Champ.LIEU_DE_NAISSANCE, "Lyon (69)", Optional.empty(),
                    Optional.of(MotifEcart.NON_LU_ILLISIBLE)),
            new ComparaisonChamp(Champ.NUMERO_DOCUMENT, "AB12CD345", Optional.of("AB12CD845"),
                    Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
            new ComparaisonChamp(Champ.DATE_EXPIRATION, "03/05/2033", Optional.of("03 05 2033"), Optional.empty())));

    private final List<NumeroDossier> demandes = new ArrayList<>();
    private Optional<DetailDossier> enBase = Optional.of(new DetailDossier(NUMERO, LocalDate.of(2026, 12, 19),
            StatutDossier.OCR_TERMINE, Optional.empty(), TypeDocument.PNG, Optional.of("Martin"), SAISIES,
            Optional.of(FIGEE)));
    private final ConsulterDossier casDUsage = numero -> {
        demandes.add(numero);
        return enBase.filter(detail -> detail.numero().equals(numero));
    };

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new DetailDossierControleur(casDUsage)).build();
    }

    @Test
    void le_detail_repond_200_no_store_avec_les_6_champs_de_la_comparaison_enregistree() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.comparee").value(true))
                .andExpect(jsonPath("$.champsEnErreur").value(3))
                .andExpect(jsonPath("$.nomDUsage").value("Martin"))
                .andExpect(jsonPath("$.champs[*].champ").value(org.hamcrest.Matchers.contains("nomDeNaissance",
                        "prenoms", "dateDeNaissance", "lieuDeNaissance", "numeroDocument", "dateExpiration")))
                .andExpect(jsonPath("$.champs[1].valeurSaisie").value("MARIE LOUISE"))
                .andExpect(jsonPath("$.champs[3].valeurLue").isEmpty())
                .andExpect(jsonPath("$.champs[3].motif").value("NON_LU_ILLISIBLE"));
        assertThat(demandes).containsExactly(NUMERO);
    }

    @Test
    void sans_comparaison_les_valeurs_de_comparaison_valent_null_et_sont_ecrites() throws Exception {
        enBase = Optional.of(new DetailDossier(NUMERO, LocalDate.of(2026, 12, 19), StatutDossier.OCR_ECHEC,
                Optional.of(CauseEchecOcr.DELAI_DEPASSE), TypeDocument.PDF, Optional.empty(), SAISIES, Optional.empty()));

        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000003"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"numero": "OCR-2026-000003", "deposeLe": "2026-12-19", "statut": "OCR_ECHEC",
                         "causeEchec": "DELAI_DEPASSE", "typePiece": "PDF", "nomDUsage": null, "comparee": false,
                         "champsEnErreur": null, "valideLe": null, "champs": [
                           {"champ": "nomDeNaissance", "valeurSaisie": "Dupont", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null},
                           {"champ": "prenoms", "valeurSaisie": "Marie, Louise", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null},
                           {"champ": "dateDeNaissance", "valeurSaisie": "14/07/1990", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null},
                           {"champ": "lieuDeNaissance", "valeurSaisie": "Lyon (69)", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null},
                           {"champ": "numeroDocument", "valeurSaisie": "AB12CD345", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null},
                           {"champ": "dateExpiration", "valeurSaisie": "03/05/2033", "valeurLue": null, "verdict": null, "motif": null,
                            "valeurRetenue": null, "origine": null}
                         ]}""", true));
    }

    @Test
    void un_numero_inconnu_repond_404_DOSSIER_INCONNU_no_store() throws Exception {
        mockMvc().perform(get("/api/agent/dossiers/OCR-2026-000999"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "numero", "code": "DOSSIER_INCONNU"}]}""", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"OCR-26-3", "ocr-2026-000003", "OCR-2026-000000", "3", "OCR-2026-000003x"})
    void un_numero_mal_forme_repond_404_DOSSIER_INCONNU_sans_appeler_le_cas_d_usage(String numero) throws Exception {
        mockMvc().perform(get("/api/agent/dossiers/{numero}", numero))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"erreurs": [{"champ": "numero", "code": "DOSSIER_INCONNU"}]}""", true));
        assertThat(demandes).isEmpty();
    }

    @Test
    void une_panne_repond_500_sans_detail_et_ne_journalise_que_la_classe(CapturedOutput journaux) throws Exception {
        ConsulterDossier enPanne = numero -> {
            throw new IllegalStateException("Dupont Marie Lyon AB12CD345");
        };

        MockMvcBuilders.standaloneSetup(new DetailDossierControleur(enPanne)).setControllerAdvice(new ErreursLectureAgent())
                .build()
                .perform(get("/api/agent/dossiers/OCR-2026-000003"))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"message": "Erreur interne, réessayez plus tard"}""", true));
        assertThat(journaux.getAll()).contains("IllegalStateException", "OCR-2026-000003")
                .doesNotContain("Dupont", "Marie", "Lyon", "AB12CD345");
    }
}
