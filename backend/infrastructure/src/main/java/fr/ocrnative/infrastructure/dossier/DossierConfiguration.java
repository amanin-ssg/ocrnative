package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.application.dossier.DepotDeDossier;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.TailleMaximale;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.stockage.StockageDisque;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

/**
 * Assemblage du dépôt de dossier : adaptateurs, cas d'usage et limite de taille.
 * <p>
 * Le cas d'usage n'est pas transactionnel : le numéro est réservé en autocommit, pour ne pas tenir
 * le verrou du compteur pendant l'écriture du fichier ni réutiliser un numéro après un rollback.
 */
@Configuration(proxyBeanMethods = false)
class DossierConfiguration {

    /** Marge de la requête au-delà du fichier : la partie identité et l'enveloppe multipart. */
    private static final DataSize MARGE_REQUETE = DataSize.ofMegabytes(1);

    @Bean
    StockageDisque stockageDocument(@Value("${ocrnative.documents.repertoire}") Path repertoire) {
        return new StockageDisque(repertoire);
    }

    @Bean
    AnalysePdfBox analyseDocument() {
        return new AnalysePdfBox();
    }

    @Bean
    TailleMaximale tailleMaximale(@Value("${ocrnative.depot.taille-max}") DataSize tailleMax) {
        return new TailleMaximale(tailleMax.toBytes());
    }

    @Bean
    DeposerDossier deposerDossier(Dossiers dossiers, StockageDocument stockage, AnalyseDocument analyse, Horloge horloge,
                                  TailleMaximale tailleMaximale) {
        return new DepotDeDossier(dossiers, stockage, analyse, horloge, tailleMaximale);
    }

    /** Même limite que le domaine pour le fichier ; Spring la vérifie avant de lire la requête en entier. */
    @Bean
    MultipartConfigElement multipartConfigElement(TailleMaximale tailleMaximale) {
        long fichier = tailleMaximale.octets();
        return new MultipartConfigElement("", fichier, fichier + MARGE_REQUETE.toBytes(), 0);
    }
}
