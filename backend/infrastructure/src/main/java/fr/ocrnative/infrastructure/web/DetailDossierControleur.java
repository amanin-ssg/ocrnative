package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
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
import java.util.stream.IntStream;

/**
 * Adaptateur web du détail d'un dossier (US-11.2, #115) : {@code GET /api/agent/dossiers/{numero}}. Il traduit le
 * détail, sans règle métier. La réponse contient des données d'identité : jamais mise en cache, et aucune valeur
 * dans les journaux (le numéro seul est permis). Pas d'authentification (POC). Les pannes sont traitées par
 * {@link ErreursLectureAgent}.
 */
@RestController
@RequestMapping("/api/agent/dossiers/{numero}")
public class DetailDossierControleur {

    static final CorpsErreurs DOSSIER_INCONNU =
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
                        String nomDUsage, boolean comparee, Integer champsEnErreur, String valideLe,
                        List<ChampEnvoye> champs) {

        static DetailEnvoye de(DetailDossier detail) {
            List<ChampEnvoye> champs = detail.comparaison()
                    .map(DetailEnvoye::compares)
                    .orElseGet(() -> detail.saisies().stream().map(ChampEnvoye::saisi).toList());
            // un dossier VALIDE porte, sur chaque champ, la valeur retenue et son origine (#135)
            List<ChampEnvoye> avecValeursRetenues = detail.validation()
                    .map(validation -> IntStream.range(0, champs.size())
                            .mapToObj(i -> champs.get(i).retenue(validation.valeurs().get(i))).toList())
                    .orElse(champs);
            return new DetailEnvoye(detail.numero().valeur(), detail.deposeLe().toString(), detail.statut().name(),
                    detail.causeEchec().map(Enum::name).orElse(null), detail.typePiece().name(),
                    detail.nomDUsage().orElse(null), detail.comparaison().isPresent(),
                    detail.champsEnErreur().orElse(null),
                    detail.validation().map(validation -> validation.valideLe().toString()).orElse(null),
                    avecValeursRetenues);
        }

        /** Avec une comparaison, la valeur saisie montrée est celle qui a été comparée (comparaison figée). */
        private static List<ChampEnvoye> compares(ComparaisonIdentite comparaison) {
            return comparaison.champs().stream().map(ChampEnvoye::compare).toList();
        }
    }

    /** valeurRetenue et origine restent {@code null} tant que le dossier n'est pas VALIDE. */
    record ChampEnvoye(String champ, String valeurSaisie, String valeurLue, String verdict, String motif,
                       String valeurRetenue, String origine) {

        static ChampEnvoye saisi(DetailDossier.ChampSaisi saisi) {
            return new ChampEnvoye(saisi.champ().cle(), saisi.valeur(), null, null, null, null, null);
        }

        static ChampEnvoye compare(ComparaisonChamp compare) {
            return new ChampEnvoye(compare.champ().cle(), compare.saisie(), compare.lue().orElse(null),
                    compare.verdict().name(), compare.motif().map(Enum::name).orElse(null), null, null);
        }

        ChampEnvoye retenue(ValeurRetenue retenue) {
            if (!retenue.champ().cle().equals(champ)) {
                throw new IllegalStateException("Valeur retenue de " + retenue.champ() + " face au champ " + champ);
            }
            return new ChampEnvoye(champ, valeurSaisie, valeurLue, verdict, motif, retenue.valeur(),
                    retenue.origine().name());
        }
    }

    /** Un numéro mal formé ne peut désigner aucun dossier : 404, comme un numéro inconnu. */
    @GetMapping
    public ResponseEntity<Object> detail(@PathVariable String numero) {
        Optional<DetailDossier> detail = NumeroDossier.lire(numero).flatMap(consulterDossier::consulter);
        if (detail.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore()).body(DOSSIER_INCONNU);
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(DetailEnvoye.de(detail.get()));
    }
}
