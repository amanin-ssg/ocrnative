package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.application.dossier.ConsultationDUnDossier;
import fr.ocrnative.application.dossier.ConsultationDuDocument;
import fr.ocrnative.application.dossier.ConsultationDesDossiers;
import fr.ocrnative.application.dossier.DepotDeDossier;
import fr.ocrnative.application.dossier.ValidationDUnDossier;
import fr.ocrnative.application.port.in.ConsulterDocument;
import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.PiecesDossiers;
import fr.ocrnative.application.port.out.RenduDocument;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.TailleMaximale;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.analyse.RenduPdfBox;
import fr.ocrnative.infrastructure.stockage.StockageDisque;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

/**
 * Assemblage du dépôt de dossier (adaptateurs, cas d'usage et limite de taille) et de la consultation par l'agent.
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

    @Bean
    ConsulterDossiers consulterDossiers(ResumesDossiers resumes) {
        return new ConsultationDesDossiers(resumes);
    }

    @Bean
    ConsulterDossier consulterDossier(DetailsDossiers details) {
        return new ConsultationDUnDossier(details);
    }

    @Bean
    ValiderDossier validerDossier(ValidationsDossiers validations, DetailsDossiers details, Horloge horloge) {
        return new JournalDesValidations(new ValidationDUnDossier(validations, details, horloge));
    }

    @Bean
    RenduPdfBox renduDocument() {
        return new RenduPdfBox();
    }

    @Bean
    ConsulterDocument consulterDocument(PiecesDossiers pieces, StockageDocument stockage, RenduDocument rendu) {
        return new ConsultationDuDocument(pieces, stockage, rendu);
    }

    /** Même limite que le domaine pour le fichier ; Spring la vérifie avant de lire la requête en entier. */
    @Bean
    MultipartConfigElement multipartConfigElement(TailleMaximale tailleMaximale) {
        long fichier = tailleMaximale.octets();
        return new MultipartConfigElement("", fichier, tailleMaxRequete(tailleMaximale), 0);
    }

    /**
     * Une requête trop grosse est refusée avant d'être lue en entier. Tomcat lit (« avale ») le reste jusqu'à
     * {@code maxSwallowSize} avant de répondre 413 ; au-delà, il coupe la connexion et le client ne reçoit pas la
     * réponse (2 Mo par défaut). On avale jusqu'à deux fois la requête maximale, au-dessus de la limite de nginx
     * (fichier + 1 Mo) : au-delà, seul un appel direct au backend, hors démo, voit la connexion coupée.
     * Appliqué en dernier, après {@code server.tomcat.max-swallow-size} et sa valeur par défaut.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> lectureDesRequetesRefusees(TailleMaximale tailleMaximale) {
        long aAvaler = 2 * tailleMaxRequete(tailleMaximale);
        return usine -> usine.addConnectorCustomizers(
                connecteur -> connecteur.setProperty("maxSwallowSize", Long.toString(aAvaler)));
    }

    private static long tailleMaxRequete(TailleMaximale tailleMaximale) {
        return tailleMaximale.octets() + MARGE_REQUETE.toBytes();
    }
}
