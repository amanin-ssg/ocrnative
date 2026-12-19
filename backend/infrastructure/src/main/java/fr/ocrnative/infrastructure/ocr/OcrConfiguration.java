package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.domain.dossier.AnalyseContenu;
import fr.ocrnative.infrastructure.ocr.factice.CasFactice;
import fr.ocrnative.infrastructure.ocr.factice.FixturesOcrFactice;
import fr.ocrnative.infrastructure.ocr.factice.OcrFactice;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Assemblage du fournisseur OCR. Pour l'instant le faux fournisseur ; le choix par configuration arrive avec #74.
 * Une fixture absente ou mal formée, ou un cas par défaut inconnu, fait échouer le démarrage.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProprietesOcrFactice.class)
class OcrConfiguration {

    @Bean
    OcrFactice ocrFactice(ProprietesOcrFactice proprietes, AnalyseContenu analyse) {
        return new OcrFactice(FixturesOcrFactice.charger(proprietes.repertoire()), cas(proprietes.casParDefaut()),
                proprietes.delai(), analyse);
    }

    private static CasFactice cas(String nom) {
        return Arrays.stream(CasFactice.values())
                .filter(cas -> cas.nom().equals(nom))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Cas par défaut du faux fournisseur OCR inconnu : " + nom
                        + ". Valeurs possibles : " + Arrays.stream(CasFactice.values()).map(CasFactice::nom)
                        .collect(Collectors.joining(", "))));
    }
}
