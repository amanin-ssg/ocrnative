package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DossierTest {

    private static final LocalDate LE_19_DECEMBRE_2026 = LocalDate.of(2026, 12, 19);
    private static final Instant LE_19_DECEMBRE_2026_A_10H = Instant.parse("2026-12-19T09:00:00Z");
    private static final IdentifiantDossier ID = IdentifiantDossier.nouveau();
    private static final PieceJointe PIECE = new PieceJointe(TypeDocument.JPEG, 3_145_728, 1, new Empreinte("a".repeat(64)),
            new ReferenceStockage(ID.valeur().toString()));

    static IdentiteDeclaree identite() {
        SaisieIdentite saisie = new SaisieIdentite(" Dupont ", null, "Marie", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "ab12 cd345", new SaisieDate("03", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> LE_19_DECEMBRE_2026_A_10H)).identite();
    }

    @Test
    void un_dossier_soumis_a_le_statut_SOUMIS_et_garde_identite_et_piece() {
        Dossier dossier = Dossier.soumettre(ID, new NumeroDossier(2026, 42), LE_19_DECEMBRE_2026_A_10H, identite(), PIECE);

        assertThat(dossier.statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(dossier.numero().valeur()).isEqualTo("OCR-2026-000042");
        assertThat(dossier.soumisLe()).isEqualTo(LE_19_DECEMBRE_2026);
        assertThat(dossier.identite().nomDeNaissance().brute()).isEqualTo(" Dupont ");
        assertThat(dossier.identite().nomDeNaissance().valeur()).isEqualTo("Dupont");
        assertThat(dossier.piece()).isEqualTo(PIECE);
    }

    @Test
    void le_numero_porte_l_annee_de_soumission() {
        assertThatThrownBy(() -> Dossier.soumettre(ID, new NumeroDossier(2025, 42), LE_19_DECEMBRE_2026_A_10H, identite(), PIECE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
