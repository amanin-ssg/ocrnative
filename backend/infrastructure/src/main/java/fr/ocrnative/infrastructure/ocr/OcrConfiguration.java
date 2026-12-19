package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.AnalyseContenu;
import fr.ocrnative.infrastructure.ocr.factice.CasFactice;
import fr.ocrnative.infrastructure.ocr.factice.FixturesOcrFactice;
import fr.ocrnative.infrastructure.ocr.factice.OcrFactice;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Assemblage du fournisseur OCR. Pour l'instant le faux fournisseur ; le choix par configuration arrive avec #74.
 * Une fixture absente ou mal formée, ou un cas par défaut inconnu, fait échouer le démarrage.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProprietesOcrFactice.class)
class OcrConfiguration {

    /** Typé par le port : le reste du contexte ne connaît que {@link OcrProvider}. */
    @Bean
    OcrProvider ocrFactice(ProprietesOcrFactice proprietes, AnalyseContenu analyse) {
        CasFactice casParDefaut = CasFactice.depuisNom(proprietes.casParDefaut()).orElseThrow(() ->
                new IllegalStateException("Cas par défaut du faux fournisseur OCR inconnu : " + proprietes.casParDefaut()
                        + ". Valeurs possibles : " + CasFactice.nomsPossibles()));
        return new OcrFactice(FixturesOcrFactice.charger(proprietes.repertoire()), casParDefaut, proprietes.delai(),
                analyse);
    }
}
