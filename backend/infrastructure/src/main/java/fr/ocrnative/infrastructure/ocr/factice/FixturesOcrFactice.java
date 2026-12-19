package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Les 4 lectures préparées et la table des empreintes SHA-256 des images de démo ({@code demo/cartes}).
 *
 * <p>Format d'une fixture : {@code {"lecture": "REUSSIE", "champs": {"nomDeNaissance": {"etat": "LUE", "texte": "DUPONT"},
 * …, "lieuDeNaissance": {"etat": "ILLISIBLE"}}}} (les 6 champs sont obligatoires ; états LUE, ABSENTE, ILLISIBLE)
 * ou {@code {"lecture": "ECHOUEE", "cause": "DOCUMENT_NON_RECONNU"}}. Table : {@code {"<sha256>": {"image": "carte-….png",
 * "cas": "conforme"}}}. Toute erreur lève {@link FixtureOcrInvalide} en nommant le fichier : l'application ne démarre pas.
 */
public record FixturesOcrFactice(Map<CasFactice, LectureOcr> lectures, Map<String, CasFactice> casParEmpreinte) {

    static final String CORRESPONDANCES = "correspondances.json";

    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public FixturesOcrFactice {
        lectures = Map.copyOf(lectures);
        casParEmpreinte = Map.copyOf(casParEmpreinte);
    }

    /** Charge les fixtures depuis un répertoire du classpath, par exemple {@code ocr-factice}. */
    public static FixturesOcrFactice charger(String repertoire) {
        Map<CasFactice, LectureOcr> lectures = new EnumMap<>(CasFactice.class);
        for (CasFactice cas : CasFactice.values()) {
            lectures.put(cas, lecture(lire(repertoire, cas.fichier()), cas.fichier()));
        }
        return new FixturesOcrFactice(lectures, correspondances(lire(repertoire, CORRESPONDANCES)));
    }

    private static JsonNode lire(String repertoire, String fichier) {
        String chemin = "/" + repertoire + "/" + fichier;
        try (InputStream entree = FixturesOcrFactice.class.getResourceAsStream(chemin)) {
            if (entree == null) {
                throw new FixtureOcrInvalide("Fixture OCR absente : " + chemin);
            }
            return JSON.readTree(entree);
        } catch (IOException | JacksonException erreur) {
            throw new FixtureOcrInvalide("Fixture OCR illisible : " + chemin, erreur);
        }
    }

    private static LectureOcr lecture(JsonNode racine, String fichier) {
        String type = texte(racine, "lecture", fichier);
        return switch (type) {
            case "REUSSIE" -> new LectureOcr.Reussie(champs(objet(racine, "champs", fichier), fichier));
            case "ECHOUEE" -> new LectureOcr.Echouee(enumeration(CauseEchecOcr.class, texte(racine, "cause", fichier),
                    "cause", fichier));
            default -> throw invalide(fichier, "lecture « " + type + " » inconnue (REUSSIE ou ECHOUEE)");
        };
    }

    private static ChampsLus champs(JsonNode champs, String fichier) {
        return new ChampsLus(valeur(champs, "nomDeNaissance", fichier), valeur(champs, "prenoms", fichier),
                valeur(champs, "dateDeNaissance", fichier), valeur(champs, "lieuDeNaissance", fichier),
                valeur(champs, "numeroDocument", fichier), valeur(champs, "dateExpiration", fichier));
    }

    private static ValeurLue valeur(JsonNode champs, String champ, String fichier) {
        JsonNode valeur = objet(champs, champ, fichier);
        String etat = texte(valeur, "etat", fichier);
        return switch (etat) {
            case "LUE" -> {
                try {
                    yield ValeurLue.lue(texte(valeur, "texte", fichier));
                } catch (IllegalArgumentException vide) {
                    throw invalide(fichier, "texte vide pour " + champ + " (utiliser l'état ABSENTE)");
                }
            }
            case "ABSENTE" -> ValeurLue.absente();
            case "ILLISIBLE" -> ValeurLue.illisible();
            default -> throw invalide(fichier, "état « " + etat + " » inconnu pour " + champ
                    + " (LUE, ABSENTE ou ILLISIBLE)");
        };
    }

    private static Map<String, CasFactice> correspondances(JsonNode table) {
        if (!table.isObject()) {
            throw invalide(CORRESPONDANCES, "un objet {empreinte: {image, cas}} est attendu");
        }
        Map<String, CasFactice> casParEmpreinte = new HashMap<>();
        for (String empreinte : table.propertyNames()) {
            if (!SHA256.matcher(empreinte).matches()) {
                throw invalide(CORRESPONDANCES, "« " + empreinte + " » n'est pas un SHA-256 hexadécimal en minuscules");
            }
            JsonNode entree = table.get(empreinte);
            texte(entree, "image", CORRESPONDANCES);
            String cas = texte(entree, "cas", CORRESPONDANCES);
            casParEmpreinte.put(empreinte, casNomme(cas).orElseThrow(() -> invalide(CORRESPONDANCES,
                    "cas « " + cas + " » inconnu (conforme, ecarts, echec ou indisponible)")));
        }
        return casParEmpreinte;
    }

    /** Le cas dont le nom de configuration est donné ({@code ecarts}), vide s'il n'existe pas. */
    static Optional<CasFactice> casNomme(String nom) {
        for (CasFactice cas : CasFactice.values()) {
            if (cas.nom().equals(nom)) {
                return Optional.of(cas);
            }
        }
        return Optional.empty();
    }

    private static JsonNode objet(JsonNode parent, String champ, String fichier) {
        JsonNode valeur = parent.get(champ);
        if (valeur == null || !valeur.isObject()) {
            throw invalide(fichier, "objet « " + champ + " » manquant");
        }
        return valeur;
    }

    private static String texte(JsonNode parent, String champ, String fichier) {
        JsonNode valeur = parent.get(champ);
        if (valeur == null || !valeur.isString()) {
            throw invalide(fichier, "texte « " + champ + " » manquant");
        }
        return valeur.asString();
    }

    private static <E extends Enum<E>> E enumeration(Class<E> type, String valeur, String champ, String fichier) {
        try {
            return Enum.valueOf(type, valeur);
        } catch (IllegalArgumentException inconnue) {
            throw invalide(fichier, champ + " « " + valeur + " » inconnue");
        }
    }

    private static FixtureOcrInvalide invalide(String fichier, String detail) {
        return new FixtureOcrInvalide("Fixture OCR " + fichier + " mal formée : " + detail);
    }
}
