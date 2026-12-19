package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.DeposerDossier;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.saisie.CodeErreur;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;

/**
 * Adaptateur web du dépôt (US-6.3) : il traduit la requête multipart en {@link DemandeDepot} et le résultat
 * en réponse HTTP, sans aucune règle métier. Ni le nom du fichier ni la saisie ne sont journalisés.
 */
@RestController
@RequestMapping("/api/dossiers")
public class DepotDossierControleur {

    private static final Logger JOURNAL = LoggerFactory.getLogger(DepotDossierControleur.class);
    private static final SaisieIdentite SAISIE_VIDE = new SaisieIdentite(null, null, null, null, null, null, null);

    private final DeposerDossier deposerDossier;

    public DepotDossierControleur(DeposerDossier deposerDossier) {
        this.deposerDossier = Objects.requireNonNull(deposerDossier, "deposerDossier");
    }

    /** Partie « identite » : la saisie brute du front, dates en trois parties. */
    record IdentiteRecue(String nomDeNaissance, String nomDUsage, String prenoms, DateRecue dateDeNaissance,
                         String lieuDeNaissance, String numeroDocument, DateRecue dateExpiration) {

        SaisieIdentite versSaisie() {
            return new SaisieIdentite(nomDeNaissance, nomDUsage, prenoms, DateRecue.versSaisie(dateDeNaissance),
                    lieuDeNaissance, numeroDocument, DateRecue.versSaisie(dateExpiration));
        }
    }

    record DateRecue(String jour, String mois, String annee) {

        static SaisieDate versSaisie(DateRecue date) {
            return date == null ? null : new SaisieDate(date.jour(), date.mois(), date.annee());
        }
    }

    record NumeroCree(String numero) {
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Object> deposer(@RequestPart(name = "identite", required = false) IdentiteRecue identite,
                                          @RequestPart(name = "fichier", required = false) MultipartFile fichier)
            throws IOException {
        SaisieIdentite saisie = identite == null ? SAISIE_VIDE : identite.versSaisie();
        byte[] contenu = fichier == null ? null : fichier.getBytes();

        return switch (deposerDossier.deposer(new DemandeDepot(saisie, contenu))) {
            case ResultatDepot.Depose depose -> ResponseEntity
                    .created(URI.create("/api/dossiers/" + depose.numero().valeur()))
                    .body(new NumeroCree(depose.numero().valeur()));
            // 413 si la pièce est trop lourde, même avec d'autres erreurs. Inatteignable en HTTP : Spring refuse
            // déjà la requête à la même limite que le domaine, avant le cas d'usage.
            case ResultatDepot.Refuse refuse -> ResponseEntity
                    .status(refuse.erreurs().stream().anyMatch(erreur -> erreur.code() == CodeErreur.FICHIER_TROP_LOURD)
                            ? HttpStatus.CONTENT_TOO_LARGE : HttpStatus.BAD_REQUEST)
                    .body(CorpsErreurs.de(refuse.erreurs()));
        };
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<CorpsMessage> requeteMalFormee() {
        return ResponseEntity.badRequest().body(new CorpsMessage("Requête mal formée"));
    }

    /**
     * Le message d'une erreur SQL peut contenir la saisie : on journalise la classe de l'exception et l'endroit
     * où elle a été levée (première ligne de pile), jamais son message.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<CorpsMessage> erreurInterne(Exception echec) {
        StackTraceElement[] pile = echec.getStackTrace();
        JOURNAL.error("Dépôt de dossier en échec : {} à {}", echec.getClass().getName(),
                pile.length == 0 ? "?" : pile[0]);
        return ResponseEntity.internalServerError().body(new CorpsMessage("Erreur interne, réessayez plus tard"));
    }
}
