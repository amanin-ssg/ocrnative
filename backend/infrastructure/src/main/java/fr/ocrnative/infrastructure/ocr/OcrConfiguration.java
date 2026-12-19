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

/**
 * Assemblage du fournisseur OCR, choisi par la propriété {@code ocrnative.ocr.fournisseur}
 * ({@code OCRNATIVE_OCR_FOURNISSEUR}, {@code factice} par défaut). Un seul bean {@link OcrProvider} : le reste
 * du contexte ne connaît que le port. Un fournisseur inconnu, une fixture absente ou mal formée, ou un cas par défaut
 * inconnu fait échouer le démarrage. L'adaptateur réel (#13) ajoutera sa valeur à {@link FournisseurOcr} et au README.
 *
 * <p>Pour #13 : les propriétés de l'adaptateur réel (clé d'API, URL) ne doivent être exigées que s'il est choisi.
 * Des {@code @ConfigurationProperties @Validated} avec une clé obligatoire, reçues par cette méthode, empêcheraient
 * la démo factice de démarrer sans clé : les valider dans sa seule branche, ou passer à un bean conditionnel
 * par adaptateur en gardant le refus des valeurs inconnues.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProprietesOcrFactice.class)
class OcrConfiguration {

    @Bean
    OcrProvider ocrProvider(@Value("${ocrnative.ocr.fournisseur:factice}") String nom,
                            ProprietesOcrFactice proprietesFactice, AnalyseContenu analyse) {
        FournisseurOcr fournisseur = FournisseurOcr.depuisNom(nom).orElseThrow(() -> new IllegalStateException(
                "Fournisseur OCR inconnu : " + nom.strip() + ". Valeurs possibles : " + FournisseurOcr.nomsPossibles()));
        return switch (fournisseur) {
            case FACTICE -> factice(proprietesFactice, analyse);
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
