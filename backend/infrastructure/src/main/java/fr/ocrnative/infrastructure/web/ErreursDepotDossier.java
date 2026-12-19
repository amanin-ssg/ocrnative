package fr.ocrnative.infrastructure.web;

import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.List;

/**
 * Le dépassement de taille est levé à la lecture du multipart, avant que Spring connaisse le contrôleur :
 * il ne peut donc être traité que par un conseil global. Même corps que la limite de nginx.
 */
@RestControllerAdvice
public class ErreursDepotDossier {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<CorpsErreurs> fichierTropLourd() {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(CorpsErreurs.de(List.of(new ErreurDeSaisie(Champ.FICHIER, CodeErreur.FICHIER_TROP_LOURD))));
    }

    /** Multipart illisible (frontière absente, corps tronqué). Après le cas de la taille, qui en hérite. */
    @ExceptionHandler(MultipartException.class)
    ResponseEntity<CorpsMessage> multipartIllisible() {
        return ResponseEntity.badRequest().body(new CorpsMessage("Requête mal formée"));
    }
}
