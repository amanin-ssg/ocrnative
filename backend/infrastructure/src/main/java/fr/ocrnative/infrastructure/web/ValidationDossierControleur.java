package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.in.ValiderDossier;
import fr.ocrnative.domain.decision.Choix;
import fr.ocrnative.domain.decision.Correction;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Adaptateur web de la validation par l'agent (US-12.3, #135) :
 * {@code POST /api/agent/dossiers/{numero}/validation}, contrat docs/contrat-validation-dossier.json.
 * <p>
 * Le corps est lu strictement, sans règle métier : un champ inconnu, non comparé ou répété, une retenue inconnue, une
 * correction absente, en trop ou du mauvais type, une clé inattendue donnent 400 « Requête mal formée », sans appeler
 * le cas d'usage. Une correction vide est transmise : c'est au domaine de la refuser (OBLIGATOIRE). Requête et réponse
 * portent des données d'identité : jamais en cache, et rien dans les journaux (ni le corps, ni les messages
 * d'exception ; les pannes passent par {@link ErreursLectureAgent}). Pas d'authentification (POC).
 */
@RestController
@RequestMapping("/api/agent/dossiers/{numero}/validation")
public class ValidationDossierControleur {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final CorpsMessage MAL_FORMEE = new CorpsMessage("Requête mal formée");
    private static final Set<String> CLES_DU_CORPS = Set.of("champs", "controleManuelAtteste");
    private static final Set<String> CLES_D_UN_CHAMP = Set.of("champ", "retenue", "correction");
    private static final Set<String> CLES_D_UNE_DATE = Set.of("jour", "mois", "annee");

    private final ValiderDossier validerDossier;

    public ValidationDossierControleur(ValiderDossier validerDossier) {
        this.validerDossier = Objects.requireNonNull(validerDossier, "validerDossier");
    }

    /** Un numéro mal formé ne peut désigner aucun dossier : 404, comme un numéro inconnu, avant de lire le corps. */
    @PostMapping
    public ResponseEntity<Object> valider(@PathVariable String numero, @RequestBody(required = false) String corps) {
        Optional<NumeroDossier> lu = NumeroDossier.lire(numero);
        if (lu.isEmpty()) {
            return reponse(HttpStatus.NOT_FOUND, DetailDossierControleur.DOSSIER_INCONNU);
        }
        Optional<DecisionAgent> decision = decision(corps);
        if (decision.isEmpty()) {
            return reponse(HttpStatus.BAD_REQUEST, MAL_FORMEE);
        }
        return switch (validerDossier.valider(lu.get(), decision.get())) {
            case ResultatValidationDossier.Validee(var detail) ->
                    reponse(HttpStatus.OK, DetailDossierControleur.DetailEnvoye.de(detail));
            case ResultatValidationDossier.Refusee(var erreurs) ->
                    reponse(HttpStatus.BAD_REQUEST, CorpsErreurs.de(erreurs));
            case ResultatValidationDossier.DossierInconnu() ->
                    reponse(HttpStatus.NOT_FOUND, DetailDossierControleur.DOSSIER_INCONNU);
            case ResultatValidationDossier.NonValidable(CodeErreur code) -> reponse(HttpStatus.CONFLICT,
                    new CorpsErreurs(List.of(new CorpsErreurs.Erreur("statut", code.name()))));
        };
    }

    private static ResponseEntity<Object> reponse(HttpStatus statut, Object corps) {
        return ResponseEntity.status(statut).cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
                .body(corps);
    }

    /** La décision décrite par le corps, ou rien s'il est mal formé. */
    private static Optional<DecisionAgent> decision(String corps) {
        if (corps == null || corps.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode racine = JSON.readTree(corps);
            if (!objetAvecCles(racine, CLES_DU_CORPS, CLES_DU_CORPS) || !racine.get("champs").isArray()
                    || !racine.get("controleManuelAtteste").isBoolean()) {
                return Optional.empty();
            }
            Map<Champ, Choix> choix = new EnumMap<>(Champ.class);
            for (JsonNode element : racine.get("champs")) {
                if (!objetAvecCles(element, Set.of("champ", "retenue"), CLES_D_UN_CHAMP)
                        || !element.get("champ").isString() || !element.get("retenue").isString()) {
                    return Optional.empty();
                }
                Champ champ = Champ.depuisCle(element.get("champ").asString());
                Optional<Choix> choixDuChamp = choix(OrigineValeur.valueOf(element.get("retenue").asString()),
                        Optional.ofNullable(element.get("correction")));
                if (choixDuChamp.isEmpty() || choix.put(champ, choixDuChamp.get()) != null) {
                    return Optional.empty();
                }
            }
            // champs non comparés et correction du mauvais type : refusés par la décision elle-même
            return Optional.of(new DecisionAgent(choix, racine.get("controleManuelAtteste").asBoolean()));
        } catch (JacksonException | IllegalArgumentException malFormee) {
            return Optional.empty();
        }
    }

    private static Optional<Choix> choix(OrigineValeur retenue, Optional<JsonNode> correction) {
        if (retenue != OrigineValeur.CORRECTION) {
            return correction.isPresent() ? Optional.empty()
                    : Optional.of(retenue == OrigineValeur.SAISIE ? new Choix.RetenirSaisie() : new Choix.RetenirLecture());
        }
        return correction.flatMap(ValidationDossierControleur::correction).map(Choix.Corriger::new);
    }

    /** Un texte, ou une date en trois textes jour / mois / année. */
    private static Optional<Correction> correction(JsonNode correction) {
        if (correction.isString()) {
            return Optional.of(new Correction.Texte(correction.asString()));
        }
        if (objetAvecCles(correction, CLES_D_UNE_DATE, CLES_D_UNE_DATE)
                && CLES_D_UNE_DATE.stream().allMatch(cle -> correction.get(cle).isString())) {
            return Optional.of(new Correction.Date(new SaisieDate(correction.get("jour").asString(),
                    correction.get("mois").asString(), correction.get("annee").asString())));
        }
        return Optional.empty();
    }

    /** Un objet qui a toutes les clés obligatoires, et aucune hors des clés permises. */
    private static boolean objetAvecCles(JsonNode noeud, Set<String> obligatoires, Set<String> permises) {
        return noeud != null && noeud.isObject() && noeud.propertyNames().containsAll(obligatoires)
                && permises.containsAll(noeud.propertyNames());
    }
}
