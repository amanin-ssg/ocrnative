package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.dossier.TraitementDesDossiersEnAttente;
import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Branchement du traitement de lecture automatique (#83) : cas d'usage, et sa planification si
 * {@code ocrnative.ocr.traitement.actif} vaut vrai (par défaut).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProprietesTraitementOcr.class)
class TraitementOcrConfiguration {

    @Bean
    TraiterDossiersEnAttente traiterDossiersEnAttente(Dossiers dossiers, StockageDocument stockage, OcrProvider ocr,
                                                      Horloge horloge, ProprietesTraitementOcr proprietes) {
        return new TraitementDesDossiersEnAttente(dossiers, stockage, ocr, horloge, proprietes.regles(), proprietes.lot());
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBooleanProperty(name = ProprietesTraitementOcr.PREFIXE + ".actif", matchIfMissing = true)
    @EnableScheduling
    static class Planification {

        @Bean
        PlanificationTraitementOcr planificationTraitementOcr(TraiterDossiersEnAttente traitement) {
            return new PlanificationTraitementOcr(traitement);
        }
    }
}
