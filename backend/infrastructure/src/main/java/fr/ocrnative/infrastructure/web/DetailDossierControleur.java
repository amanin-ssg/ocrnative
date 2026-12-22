package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Adaptateur web du détail d'un dossier (US-11.2, #115) : {@code GET /api/agent/dossiers/{numero}}. Il traduit le
 * détail, sans règle métier. La réponse contient des données d'identité : jamais mise en cache, et aucune valeur
 * dans les journaux (le numéro seul est permis). Pas d'authentification (POC).
 */
@RestController
@RequestMapping("/api/agent/dossiers/{numero}")
public class DetailDossierControleur {

    private static final Logger JOURNAL = LoggerFactory.getLogger(DetailDossierControleur.class);
    private static final CorpsErreurs DOSSIER_INCONNU =
            new CorpsErreurs(List.of(new CorpsErreurs.Erreur("numero", "DOSSIER_INCONNU")));

    private final ConsulterDossier consulterDossier;

    public DetailDossierControleur(ConsulterDossier consulterDossier) {
        this.consulterDossier = Objects.requireNonNull(consulterDossier, "consulterDossier");
    }

    /**
     * Détail tel que le front le reçoit (contrat docs/contrat-detail-dossier.json) : toutes les clés sont écrites,
     * {@code null} compris.
     */
    record DetailEnvoye(String numero, String deposeLe, String statut, String causeEchec, String typePiece,
                        String nomDUsage, boolean comparee, Integer champsEnErreur, List<ChampEnvoye> champs) {

        static DetailEnvoye de(DetailDossier detail) {
            List<ChampEnvoye> champs = detail.comparaison()
                    .map(DetailEnvoye::compares)
                    .orElseGet(() -> detail.saisies().stream().map(ChampEnvoye::saisi).toList());
            return new DetailEnvoye(detail.numero().valeur(), detail.deposeLe().toString(), detail.statut().name(),
                    detail.causeEchec().map(Enum::name).orElse(null), detail.typePiece().name(),
                    detail.nomDUsage().orElse(null), detail.comparaison().isPresent(),
                    detail.champsEnErreur().orElse(null), champs);
        }

        /** Avec une comparaison, la valeur saisie montrée est celle qui a été comparée (comparaison figée). */
        private static List<ChampEnvoye> compares(ComparaisonIdentite comparaison) {
            return comparaison.champs().stream().map(ChampEnvoye::compare).toList();
        }
    }

    record ChampEnvoye(String champ, String valeurSaisie, String valeurLue, String verdict, String motif) {

        static ChampEnvoye saisi(DetailDossier.ChampSaisi saisi) {
            return new ChampEnvoye(saisi.champ().cle(), saisi.valeur(), null, null, null);
        }

        static ChampEnvoye compare(ComparaisonChamp compare) {
            return new ChampEnvoye(compare.champ().cle(), compare.saisie(), compare.lue().orElse(null),
                    compare.verdict().name(), compare.motif().map(Enum::name).orElse(null));
        }
    }

    /** Un numéro mal formé ne peut désigner aucun dossier : 404, comme un numéro inconnu. */
    @GetMapping
    public ResponseEntity<Object> detail(@PathVariable String numero) {
        Optional<NumeroDossier> lu = NumeroDossier.lire(numero);
        Optional<DetailDossier> detail;
        try {
            detail = lu.flatMap(consulterDossier::consulter);
        } catch (RuntimeException echec) {
            return erreurInterne(lu.orElseThrow(), echec);
        }
        if (detail.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore()).body(DOSSIER_INCONNU);
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(DetailEnvoye.de(detail.get()));
    }

    /**
     * Le message d'une erreur SQL peut contenir des valeurs : on journalise le numéro, la classe de l'exception et
     * l'endroit où elle a été levée (première ligne de pile), jamais son message.
     */
    private static ResponseEntity<Object> erreurInterne(NumeroDossier numero, RuntimeException echec) {
        StackTraceElement[] pile = echec.getStackTrace();
        JOURNAL.error("Détail du dossier {} en échec : {} à {}", numero, echec.getClass().getName(),
                pile.length == 0 ? "?" : pile[0]);
        return ResponseEntity.internalServerError().cacheControl(CacheControl.noStore())
                .body(new CorpsMessage("Erreur interne, réessayez plus tard"));
    }
}
