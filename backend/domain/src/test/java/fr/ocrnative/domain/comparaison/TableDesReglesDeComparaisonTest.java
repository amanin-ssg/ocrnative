package fr.ocrnative.domain.comparaison;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rejoue {@code docs/regles-comparaison.csv} (#92). Dans la colonne « lue », {@code \t} et {@code \}{@code uXXXX}
 * notent une tabulation et un caractère Unicode (espace insécable, espace fine) invisibles dans le fichier.
 */
class TableDesReglesDeComparaisonTest {

    private static final Pattern ECHAPPEMENT = Pattern.compile("\\\\u([0-9A-Fa-f]{4})|\\\\t");

    @ParameterizedTest(name = "{0} « {1} » / « {2} » → {3}")
    @CsvFileSource(resources = "/regles-comparaison.csv", encoding = "UTF-8", delimiter = ';',
            numLinesToSkip = 1, ignoreLeadingAndTrailingWhitespace = false, nullValues = {})
    void chaque_ligne_de_la_table_donne_le_resultat_attendu(String champ, String saisie, String lue, String resultat) {
        String texteLu = decoder(lue);

        ResultatComparaison obtenu = switch (champ) {
            case "nomDeNaissance", "prenoms", "lieuDeNaissance" -> Normalisation.comparerTextes(saisie, texteLu);
            case "numeroDocument" -> Normalisation.comparerNumeros(saisie, texteLu);
            case "dateDeNaissance", "dateExpiration" -> Normalisation.comparerDates(date(saisie), texteLu);
            default -> throw new IllegalArgumentException("Champ inconnu dans la table : " + champ);
        };

        assertThat(obtenu).isEqualTo(ResultatComparaison.valueOf(resultat));
    }

    private static LocalDate date(String jjmmaaaa) {
        String[] parties = jjmmaaaa.split("/");
        return LocalDate.of(Integer.parseInt(parties[2]), Integer.parseInt(parties[1]), Integer.parseInt(parties[0]));
    }

    private static String decoder(String valeur) {
        Matcher echappement = ECHAPPEMENT.matcher(valeur);
        StringBuilder decode = new StringBuilder();
        while (echappement.find()) {
            String caractere = echappement.group(1) == null ? "\t" : String.valueOf((char) Integer.parseInt(echappement.group(1), 16));
            echappement.appendReplacement(decode, Matcher.quoteReplacement(caractere));
        }
        return echappement.appendTail(decode).toString();
    }
}
