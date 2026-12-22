package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDocument;
import fr.ocrnative.application.port.in.DocumentDuDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Adaptateur web de l'image du document (US-11.3, #116) : {@code GET /api/agent/dossiers/{numero}/document}.
 * Toujours une image (un PDF est rendu en PNG par le cas d'usage), affichée dans la page et jamais en cache :
 * elle montre une pièce d'identité. Les pannes sont traitées par {@link ErreursLectureAgent}.
 */
@RestController
public class DocumentDossierControleur {

    private static final CorpsErreurs DOSSIER_INCONNU =
            new CorpsErreurs(List.of(new CorpsErreurs.Erreur("numero", "DOSSIER_INCONNU")));
    private static final CorpsErreurs PIECE_INTROUVABLE =
            new CorpsErreurs(List.of(new CorpsErreurs.Erreur("document", "PIECE_INTROUVABLE")));

    private static final String NOSNIFF = "X-Content-Type-Options";

    private final ConsulterDocument consulterDocument;

    public DocumentDossierControleur(ConsulterDocument consulterDocument) {
        this.consulterDocument = Objects.requireNonNull(consulterDocument, "consulterDocument");
    }

    /** Un numéro mal formé ne peut désigner aucun dossier : 404, comme un numéro inconnu. */
    @GetMapping("/api/agent/dossiers/{numero}/document")
    public ResponseEntity<Object> document(@PathVariable String numero) {
        Optional<NumeroDossier> lu = NumeroDossier.lire(numero);
        DocumentDuDossier document = lu.isPresent() ? consulterDocument.consulter(lu.get())
                : new DocumentDuDossier.DossierInconnu();
        return switch (document) {
            case DocumentDuDossier.Image image -> ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .header(NOSNIFF, "nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                    .contentType(switch (image.type()) {
                        case JPEG -> MediaType.IMAGE_JPEG;
                        case PNG -> MediaType.IMAGE_PNG;
                        case PDF -> throw new IllegalStateException("Une image n'est jamais un PDF");
                    })
                    .body(image.octets());
            case DocumentDuDossier.DossierInconnu inconnu -> introuvable(DOSSIER_INCONNU);
            case DocumentDuDossier.PieceIntrouvable introuvable -> introuvable(PIECE_INTROUVABLE);
        };
    }

    /**
     * Le front demande une image ({@code Accept: image/png, image/jpeg}) : le type JSON est fixé pour que Spring ne
     * réponde pas 406 au lieu de l'erreur.
     */
    private static ResponseEntity<Object> introuvable(CorpsErreurs corps) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore())
                .header(NOSNIFF, "nosniff").contentType(MediaType.APPLICATION_JSON).body(corps);
    }
}
