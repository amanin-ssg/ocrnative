package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Adaptateur web de la liste agent (US-10.2, #104) : {@code GET /api/agent/dossiers[?statut=]}. Il traduit le filtre
 * et les résumés, sans règle métier ; la réponse ne contient aucune donnée d'identité. Les statuts changent sans cesse
 * (lecture de fond) : la réponse n'est jamais mise en cache. Pas d'authentification (POC).
 */
@RestController
@RequestMapping("/api/agent/dossiers")
public class ListeDossiersControleur {

    private static final CorpsErreurs STATUT_INCONNU =
            new CorpsErreurs(List.of(new CorpsErreurs.Erreur("statut", "STATUT_INCONNU")));

    /**
     * Statuts acceptés par le filtre. VALIDE (#133) n'y entre qu'avec le contrat de la liste mis à jour, partagé avec
     * le front (#135) : d'ici là, il reste hors contrat (400 STATUT_INCONNU).
     */
    private static final List<StatutDossier> FILTRABLES = List.of(StatutDossier.SOUMIS, StatutDossier.OCR_EN_COURS,
            StatutDossier.OCR_TERMINE, StatutDossier.OCR_ECHEC);

    private final ConsulterDossiers consulterDossiers;

    public ListeDossiersControleur(ConsulterDossiers consulterDossiers) {
        this.consulterDossiers = Objects.requireNonNull(consulterDossiers, "consulterDossiers");
    }

    /**
     * Résumé tel que le front le reçoit : {@code champsEnErreur} et {@code causeEchec} valent {@code null} quand ils
     * ne s'appliquent pas, et sont écrits quand même (contrat docs/contrat-liste-dossiers.json).
     */
    record ResumeEnvoye(String numero, String deposeLe, String statut, Integer champsEnErreur, String causeEchec) {

        static ResumeEnvoye de(ResumeDossier resume) {
            return new ResumeEnvoye(resume.numero().valeur(), resume.deposeLe().toString(), resume.statut().name(),
                    resume.champsEnErreur().orElse(null), resume.causeEchec().map(Enum::name).orElse(null));
        }
    }

    /**
     * Sans paramètre, tous les dossiers. Un statut doit être écrit exactement comme son nom (OCR_ECHEC) ; vide,
     * en minuscules, répété ou inconnu, il donne 400 STATUT_INCONNU.
     */
    @GetMapping
    public ResponseEntity<Object> lister(@RequestParam MultiValueMap<String, String> parametres) {
        // valeurs brutes : une conversion de Spring ferait d'un « statut= » vide une absence de filtre
        Optional<Optional<StatutDossier>> filtre = filtre(parametres.get("statut"));
        if (filtre.isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(STATUT_INCONNU);
        }
        List<ResumeEnvoye> resumes = consulterDossiers.consulter(filtre.get()).stream().map(ResumeEnvoye::de).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resumes);
    }

    /** Le filtre demandé (vide : aucun), ou rien si le paramètre ne désigne pas exactement un statut. */
    private static Optional<Optional<StatutDossier>> filtre(List<String> statut) {
        if (statut == null) {
            return Optional.of(Optional.empty());
        }
        if (statut.size() != 1) {
            return Optional.empty();
        }
        return FILTRABLES.stream()
                .filter(connu -> connu.name().equals(statut.getFirst()))
                .findFirst()
                .map(Optional::of);
    }
}
