package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

/**
 * Une correction de l'agent suit exactement les règles de la saisie usager (#133, D2) : la table partagée
 * docs/regles-saisie-identite.csv est rejouée, chaque ligne devenant une correction d'un dossier en contrôle manuel
 * déposé le 18/12/2026, le jour de l'horloge figée de la table (les dates se jugent à la date de dépôt, E1).
 * Le nom d'usage n'est pas corrigeable : ses lignes ne s'appliquent pas.
 */
class TableDesReglesDeLaCorrectionTest {

    private static final LocalDate LE_18_DECEMBRE_2026 = LocalDate.of(2026, 12, 18);

    @ParameterizedTest(name = "{0} « {1} » → {2}")
    @CsvFileSource(resources = "/regles-saisie-identite.csv", encoding = "UTF-8", delimiter = ';',
            numLinesToSkip = 1, ignoreLeadingAndTrailingWhitespace = false, nullValues = {})
    void chaque_ligne_de_la_table_donne_le_meme_code_pour_une_correction(String cle, String entree, String code,
                                                                      String dateDeNaissance) {
        Champ champ = Champ.depuisCle(cle);
        assumeThat(champ).isNotEqualTo(Champ.NOM_D_USAGE);
        Map<Champ, Choix> choix = new EnumMap<>(Champ.class);
        choix.put(champ, correction(champ, vide(entree)));
        if (!vide(dateDeNaissance).isEmpty() && champ != Champ.DATE_DE_NAISSANCE) {
            choix.put(Champ.DATE_DE_NAISSANCE, correction(Champ.DATE_DE_NAISSANCE, dateDeNaissance));
        }
        DossierADecider dossier = new DossierADecider(new NumeroDossier(2026, 1), StatutDossier.OCR_ECHEC,
                LE_18_DECEMBRE_2026, DecisionTest.SAISIES, Optional.empty());

        ResultatDecision resultat = Decision.decider(dossier, new DecisionAgent(choix, true),
                Instant.parse("2027-03-01T10:00:00Z"));

        List<CodeErreur> codesDuChamp = resultat instanceof ResultatDecision.Refusee refusee
                ? refusee.erreurs().stream().filter(erreur -> erreur.champ() == champ).map(ErreurDeSaisie::code).toList()
                : List.of();
        if (vide(code).isEmpty()) {
            assertThat(codesDuChamp).isEmpty();
        } else {
            assertThat(codesDuChamp).containsExactly(CodeErreur.valueOf(code));
        }
    }

    private static Choix correction(Champ champ, String entree) {
        if (champ == Champ.DATE_DE_NAISSANCE || champ == Champ.DATE_EXPIRATION) {
            String[] parties = entree.split("/", -1);
            return new Choix.Corriger(new Correction.Date(new SaisieDate(parties[0], parties[1], parties[2])));
        }
        return new Choix.Corriger(new Correction.Texte(entree));
    }

    private static String vide(String valeur) {
        return valeur == null ? "" : valeur;
    }
}
