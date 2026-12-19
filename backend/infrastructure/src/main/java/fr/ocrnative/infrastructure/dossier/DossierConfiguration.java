package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.stockage.StockageDisque;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/**
 * Assemblage des adaptateurs du dépôt de dossier. Le cas d'usage et l'API arrivent avec #58.
 */
@Configuration(proxyBeanMethods = false)
class DossierConfiguration {

    @Bean
    StockageDisque stockageDocument(@Value("${ocrnative.documents.repertoire}") Path repertoire) {
        return new StockageDisque(repertoire);
    }

    @Bean
    AnalysePdfBox analyseDocument() {
        return new AnalysePdfBox();
    }
}
