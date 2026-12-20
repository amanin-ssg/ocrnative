package fr.ocrnative.infrastructure.ocr.traitement;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Propriétés du traitement de lecture automatique (#83).
 */
@ConfigurationProperties("ocrnative.ocr.traitement")
record ProprietesTraitementOcr(@DefaultValue("true") boolean actif,
                               @DefaultValue("5s") Duration periode,
                               @DefaultValue("5") int lot,
                               @DefaultValue("3") int essaisMax,
                               @DefaultValue("10s") Duration delaiEntreEssais,
                               @DefaultValue("2m") Duration delaiAbandon) {
}
