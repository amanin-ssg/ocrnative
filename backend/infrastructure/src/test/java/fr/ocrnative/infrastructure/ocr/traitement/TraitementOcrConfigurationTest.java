package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.LectureOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TraitementOcrConfigurationTest {

    @SuppressWarnings("unchecked")
    private static <T> T inerte(Class<T> port) {
        return (T) Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[]{port}, (proxy, methode, arguments) -> {
            throw new UnsupportedOperationException(methode.getName());
        });
    }

    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withUserConfiguration(TraitementOcrConfiguration.class)
            .withBean(Dossiers.class, () -> inerte(Dossiers.class))
            .withBean(StockageDocument.class, () -> inerte(StockageDocument.class))
            .withBean(OcrProvider.class, () -> document -> new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE))
            .withBean(Horloge.class, () -> () -> Instant.parse("2026-12-20T09:00:00Z"));

    @Test
    void par_defaut_le_traitement_est_actif_toutes_les_5_s_par_lots_de_5_avec_3_essais_10_s_et_2_min() {
        contexte.run(demarre -> {
            assertThat(demarre).hasSingleBean(TraiterDossiersEnAttente.class).hasSingleBean(PlanificationTraitementOcr.class);
            assertThat(demarre.getBean(ProprietesTraitementOcr.class)).isEqualTo(new ProprietesTraitementOcr(
                    true, Duration.ofSeconds(5), 5, 3, Duration.ofSeconds(10), Duration.ofMinutes(2)));
        });
    }

    @Test
    void les_valeurs_se_reglent_par_proprietes() {
        contexte.withPropertyValues("ocrnative.ocr.traitement.periode=1s", "ocrnative.ocr.traitement.lot=2",
                        "ocrnative.ocr.traitement.essais-max=4", "ocrnative.ocr.traitement.delai-entre-essais=3s",
                        "ocrnative.ocr.traitement.delai-abandon=30s")
                .run(demarre -> assertThat(demarre.getBean(ProprietesTraitementOcr.class)).isEqualTo(new ProprietesTraitementOcr(
                        true, Duration.ofSeconds(1), 2, 4, Duration.ofSeconds(3), Duration.ofSeconds(30))));
    }

    @Test
    void desactive_le_traitement_n_est_pas_planifie() {
        contexte.withPropertyValues("ocrnative.ocr.traitement.actif=false")
                .run(demarre -> assertThat(demarre).hasNotFailed().doesNotHaveBean(PlanificationTraitementOcr.class));
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource({"lot, 0", "essais-max, 0", "periode, 0s", "periode, -1s", "delai-entre-essais, 0s",
            "delai-abandon, 0s", "delai-abandon, -2m"})
    void une_valeur_invalide_fait_echouer_le_demarrage_en_nommant_la_propriete(String propriete, String valeur) {
        contexte.withPropertyValues("ocrnative.ocr.traitement." + propriete + "=" + valeur)
                .run(demarre -> assertThat(demarre).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("ocrnative.ocr.traitement." + propriete));
    }
}
