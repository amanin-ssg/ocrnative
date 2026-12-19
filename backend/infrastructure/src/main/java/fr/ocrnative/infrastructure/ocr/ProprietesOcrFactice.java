package fr.ocrnative.infrastructure.ocr;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Propriétés du faux fournisseur OCR.
 *
 * @param repertoire   répertoire des fixtures dans le classpath
 * @param casParDefaut cas rejoué pour un fichier qui n'est pas une image de démo : conforme, ecarts, echec, indisponible
 * @param delai        délai simulé d'une lecture, pour rendre l'asynchronisme visible en démo
 */
@ConfigurationProperties("ocrnative.ocr.factice")
record ProprietesOcrFactice(@DefaultValue("ocr-factice") String repertoire,
                            @DefaultValue("conforme") String casParDefaut,
                            @DefaultValue("2s") Duration delai) {
}
