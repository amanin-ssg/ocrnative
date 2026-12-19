package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.AnalyseContenu;
import fr.ocrnative.infrastructure.ocr.factice.CasFactice;
import fr.ocrnative.infrastructure.ocr.factice.FixturesOcrFactice;
import fr.ocrnative.infrastructure.ocr.factice.OcrFactice;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Assemblage du fournisseur OCR, choisi par la propriété {@code ocrnative.ocr.fournisseur}
 * ({@code OCRNATIVE_OCR_FOURNISSEUR}, {@code factice} par défaut). Un seul bean {@link OcrProvider} : le reste
 * du contexte ne connaît que le port. Un fournisseur inconnu, une fixture absente ou mal formée, ou un cas par défaut
 * inconnu fait échouer le démarrage. L'adaptateur réel (#13) ajoutera sa valeur à {@link #FOURNISSEURS} et au README.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProprietesOcrFactice.class)
class OcrConfiguration {

    static final String FACTICE = "factice";

    /** Valeurs possibles de {@code ocrnative.ocr.fournisseur}. */
    static final List<String> FOURNISSEURS = List.of(FACTICE);

    @Bean
    OcrProvider ocrProvider(@Value("${ocrnative.ocr.fournisseur:" + FACTICE + "}") String fournisseur,
                            ProprietesOcrFactice proprietesFactice, AnalyseContenu analyse) {
        return switch (fournisseur) {
            case FACTICE -> factice(proprietesFactice, analyse);
            default -> throw new IllegalStateException("Fournisseur OCR inconnu : " + fournisseur
                    + ". Valeurs possibles : " + String.join(", ", FOURNISSEURS));
        };
    }

    private static OcrProvider factice(ProprietesOcrFactice proprietes, AnalyseContenu analyse) {
        CasFactice casParDefaut = CasFactice.depuisNom(proprietes.casParDefaut()).orElseThrow(() ->
                new IllegalStateException("Cas par défaut du faux fournisseur OCR inconnu : " + proprietes.casParDefaut()
                        + ". Valeurs possibles : " + CasFactice.nomsPossibles()));
        return new OcrFactice(FixturesOcrFactice.charger(proprietes.repertoire()), casParDefaut, proprietes.delai(),
                analyse);
    }
}
