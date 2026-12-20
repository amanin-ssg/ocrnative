package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.domain.dossier.ReglesDeLecture;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Propriétés du traitement de lecture automatique (#83). Une valeur invalide fait échouer le démarrage
 * avec un message qui nomme la propriété.
 *
 * @param actif            planifie le traitement ; désactivé, les dossiers déposés restent SOUMIS
 * @param periode          attente entre la fin d'un cycle et le début du suivant (les cycles ne se chevauchent pas)
 * @param lot              nombre maximal de dossiers lus par cycle
 * @param essaisMax        nombre maximal d'essais de lecture d'un dossier
 * @param delaiEntreEssais attente avant de relancer une lecture en échec passager
 * @param delaiAbandon     durée au-delà de laquelle une lecture en cours est tenue pour perdue (arrêt pendant la lecture)
 */
@ConfigurationProperties(ProprietesTraitementOcr.PREFIXE)
record ProprietesTraitementOcr(@DefaultValue("true") boolean actif,
                               @DefaultValue("5s") Duration periode,
                               @DefaultValue("5") int lot,
                               @DefaultValue("3") int essaisMax,
                               @DefaultValue("10s") Duration delaiEntreEssais,
                               @DefaultValue("2m") Duration delaiAbandon) {

    static final String PREFIXE = "ocrnative.ocr.traitement";

    ProprietesTraitementOcr {
        strictementPositive("periode", periode);
        strictementPositive("delai-entre-essais", delaiEntreEssais);
        strictementPositive("delai-abandon", delaiAbandon);
        auMoinsUn("lot", lot);
        auMoinsUn("essais-max", essaisMax);
    }

    ReglesDeLecture regles() {
        return new ReglesDeLecture(essaisMax, delaiEntreEssais, delaiAbandon);
    }

    private static void strictementPositive(String propriete, Duration duree) {
        if (duree == null || !duree.isPositive()) {
            throw new IllegalArgumentException(PREFIXE + "." + propriete + " doit être une durée strictement positive : " + duree);
        }
    }

    private static void auMoinsUn(String propriete, int valeur) {
        if (valeur < 1) {
            throw new IllegalArgumentException(PREFIXE + "." + propriete + " doit valoir au moins 1 : " + valeur);
        }
    }
}
