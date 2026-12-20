package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import fr.ocrnative.domain.Horloge;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rejoue la table unique des règles, partagée avec le contrat Vitest du front,
 * avec la même horloge figée au 18/12/2026.
 * Chaque ligne modifie un seul champ d'une saisie conforme et attend le code de ce champ (vide = conforme).
 */
class TableDesReglesDeSaisieTest {

    private static final Horloge LE_18_DECEMBRE_2026 = () -> Instant.parse("2026-12-18T12:00:00Z");
    private static final String NAISSANCE_PAR_DEFAUT = "14/07/1990";

    @ParameterizedTest(name = "{0} « {1} » → {2}")
    @CsvFileSource(resources = "/regles-saisie-identite.csv", encoding = "UTF-8", delimiter = ';',
            numLinesToSkip = 1, ignoreLeadingAndTrailingWhitespace = false, nullValues = {})
    void chaque_ligne_de_la_table_donne_le_code_attendu(String champ, String entree, String code, String dateDeNaissance) {
        SaisieIdentite saisie = saisieConformeAvec(Champ.depuisCle(champ), vide(entree), vide(dateDeNaissance));

        ResultatValidation resultat = IdentiteDeclaree.valider(saisie, LE_18_DECEMBRE_2026);

        List<CodeErreur> codesDuChamp = erreurs(resultat).stream()
                .filter(erreur -> erreur.champ() == Champ.depuisCle(champ))
                .map(ErreurDeSaisie::code)
                .toList();
        if (vide(code).isEmpty()) {
            assertThat(codesDuChamp).isEmpty();
        } else {
            assertThat(codesDuChamp).containsExactly(CodeErreur.valueOf(code));
        }
    }

    private static SaisieIdentite saisieConformeAvec(Champ champ, String entree, String dateDeNaissance) {
        String naissance = dateDeNaissance.isEmpty() ? NAISSANCE_PAR_DEFAUT : dateDeNaissance;
        return new SaisieIdentite(
                champ == Champ.NOM_DE_NAISSANCE ? entree : "Dupont",
                champ == Champ.NOM_D_USAGE ? entree : null,
                champ == Champ.PRENOMS ? entree : "Marie",
                date(champ == Champ.DATE_DE_NAISSANCE ? entree : naissance),
                champ == Champ.LIEU_DE_NAISSANCE ? entree : "Lyon (69)",
                champ == Champ.NUMERO_DOCUMENT ? entree : "AB12CD345",
                date(champ == Champ.DATE_EXPIRATION ? entree : "03/05/2033"));
    }

    /** « jour/mois/annee », parties vides permises : « 18/12/ » n'a pas d'année. */
    private static SaisieDate date(String entree) {
        String[] parties = entree.split("/", -1);
        if (parties.length != 3) {
            throw new IllegalArgumentException("Date de la table mal écrite : " + entree);
        }
        return new SaisieDate(parties[0], parties[1], parties[2]);
    }

    private static List<ErreurDeSaisie> erreurs(ResultatValidation resultat) {
        return resultat instanceof ResultatValidation.Invalide invalide ? invalide.erreurs() : List.of();
    }

    private static String vide(String valeur) {
        return valeur == null ? "" : valeur;
    }
}
