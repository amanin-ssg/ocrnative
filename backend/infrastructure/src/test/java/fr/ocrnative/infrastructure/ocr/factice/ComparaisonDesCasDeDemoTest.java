package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.comparaison.Comparaison;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Les deux cas de démo du README, joués sur les fixtures réelles du faux fournisseur (#93). */
class ComparaisonDesCasDeDemoTest {

    private static final FixturesOcrFactice FIXTURES = FixturesOcrFactice.charger("ocr-factice");
    private static final Horloge LE_20_DECEMBRE_2026 = () -> Instant.parse("2026-12-20T12:00:00Z");

    private static IdentiteDeclaree saisie(String prenoms) {
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(new SaisieIdentite("Dupont", null, prenoms,
                new SaisieDate("14", "07", "1990"), "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033")),
                LE_20_DECEMBRE_2026)).identite();
    }

    private static ChampsLus champsLus(CasFactice cas) {
        return ((LectureOcr.Reussie) FIXTURES.lectures().get(cas)).champs();
    }

    @Test
    void le_cas_conforme_de_la_demo_ne_donne_aucun_ecart() {
        assertThat(Comparaison.de(saisie("Hélène, Louise"), champsLus(CasFactice.CONFORME)).nombreDErreurs()).isZero();
    }

    @Test
    void le_cas_avec_ecarts_de_la_demo_donne_3_ecarts() {
        assertThat(Comparaison.de(saisie("Marie, Louise"), champsLus(CasFactice.ECARTS)).nombreDErreurs()).isEqualTo(3);
    }
}
