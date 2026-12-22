package fr.ocrnative.infrastructure.web;

import fr.ocrnative.domain.dossier.NumeroDossier;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Optional;

/**
 * Pannes des appels agent qui portent des données d'identité (#115, #116, validation #135) : 500 générique, jamais en
 * cache.
 * Le message d'une exception (SQL, PDFBox) peut contenir des valeurs : on journalise le numéro du dossier s'il est
 * bien formé, la classe de l'exception et l'endroit où elle a été levée (première ligne de pile), jamais le message.
 */
@RestControllerAdvice(assignableTypes = {DetailDossierControleur.class, DocumentDossierControleur.class,
        ValidationDossierControleur.class})
public class ErreursLectureAgent {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ErreursLectureAgent.class);

    @ExceptionHandler(Exception.class)
    ResponseEntity<CorpsMessage> erreurInterne(Exception echec, HttpServletRequest requete) {
        StackTraceElement[] pile = echec.getStackTrace();
        JOURNAL.error("Appel agent sur le dossier {} en échec : {} à {}", numero(requete), echec.getClass().getName(),
                pile.length == 0 ? "?" : pile[0]);
        // type fixé : avec l'Accept d'image de …/document, la négociation donnerait un 406 sans corps
        return ResponseEntity.internalServerError().cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_JSON).body(new CorpsMessage("Erreur interne, réessayez plus tard"));
    }

    private static String numero(HttpServletRequest requete) {
        Object variables = requete.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return Optional.ofNullable(variables instanceof Map<?, ?> parNom ? parNom.get("numero") : null)
                .filter(String.class::isInstance).map(String.class::cast)
                .flatMap(NumeroDossier::lire).map(NumeroDossier::valeur)
                .orElse("(numéro mal formé)");
    }
}
