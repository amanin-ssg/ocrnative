package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rejoue la table des règles de la pièce jointe, partagée avec le front, avec la taille maximale par défaut (10 Mo).
 * L'analyse du contenu est simulée par les colonnes typeDetecte (signature), lisible et pages (analyse complète).
 */
class TableDesReglesDeLaPieceJointeTest {

    @ParameterizedTest(name = "{0} → {5}")
    @CsvFileSource(resources = "/regles-piece-jointe.csv", encoding = "UTF-8", delimiter = ';', numLinesToSkip = 1)
    void chaque_ligne_de_la_table_donne_le_code_attendu(String cas, Long taille, String typeDetecte, Boolean lisible,
                                                         Integer pages, String code) {
        byte[] contenu = taille == null ? null : new byte[Math.toIntExact(taille)];
        AnalyseContenu analyse = new AnalyseContenu() {
            @Override
            public Optional<TypeDocument> detecterType(byte[] octets) {
                return type(typeDetecte);
            }

            @Override
            public AnalyseFichier analyser(byte[] octets, TypeDocument typeDetecte) {
                return new AnalyseFichier(lisible, pages);
            }
        };

        PieceVerifiee.Verification verification = PieceVerifiee.verifier(contenu, analyse, TailleMaximale.PAR_DEFAUT);

        if (code == null) {
            assertThat(verification).isInstanceOf(PieceVerifiee.Verification.Conforme.class);
        } else {
            assertThat(verification).isEqualTo(new PieceVerifiee.Verification.Refusee(CodeErreur.valueOf(code)));
        }
    }

    private static Optional<TypeDocument> type(String typeDetecte) {
        return "AUTRE".equals(typeDetecte) ? Optional.empty() : Optional.of(TypeDocument.valueOf(typeDetecte));
    }
}
