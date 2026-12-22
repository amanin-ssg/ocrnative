package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Un résumé ne porte un nombre d'erreurs que lu et comparé, et une cause qu'en échec (#103). */
class ResumeDossierTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    private static final LocalDate LE_19_DECEMBRE = LocalDate.of(2026, 12, 19);

    private static ResumeDossier resume(StatutDossier statut, Optional<Integer> erreurs, Optional<CauseEchecOcr> cause) {
        return new ResumeDossier(NUMERO, LE_19_DECEMBRE, statut, erreurs, cause);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3, 6})
    void un_dossier_lu_et_compare_a_un_nombre_de_champs_en_erreur_de_0_a_6(int erreurs) {
        assertThat(resume(StatutDossier.OCR_TERMINE, Optional.of(erreurs), Optional.empty()).champsEnErreur())
                .contains(erreurs);
    }

    @Test
    void un_dossier_lu_pas_encore_compare_a_un_nombre_d_erreurs_inconnu() {
        assertThat(resume(StatutDossier.OCR_TERMINE, Optional.empty(), Optional.empty()).champsEnErreur()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 7})
    void un_nombre_de_champs_en_erreur_hors_de_0_a_6_est_refuse(int erreurs) {
        assertThatThrownBy(() -> resume(StatutDossier.OCR_TERMINE, Optional.of(erreurs), Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = {"OCR_TERMINE", "VALIDE"}, mode = EnumSource.Mode.EXCLUDE)
    void seul_un_dossier_lu_a_un_nombre_de_champs_en_erreur(StatutDossier statut) {
        Optional<CauseEchecOcr> cause = statut == StatutDossier.OCR_ECHEC
                ? Optional.of(CauseEchecOcr.PIECE_INTROUVABLE) : Optional.empty();
        assertThatThrownBy(() -> resume(statut, Optional.of(0), cause)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void un_dossier_OCR_ECHEC_a_toujours_sa_cause() {
        assertThat(resume(StatutDossier.OCR_ECHEC, Optional.empty(), Optional.of(CauseEchecOcr.DELAI_DEPASSE)).causeEchec())
                .contains(CauseEchecOcr.DELAI_DEPASSE);
        assertThatThrownBy(() -> resume(StatutDossier.OCR_ECHEC, Optional.empty(), Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = {"OCR_ECHEC", "VALIDE"}, mode = EnumSource.Mode.EXCLUDE)
    void seul_un_dossier_en_echec_a_une_cause(StatutDossier statut) {
        assertThatThrownBy(() -> resume(statut, Optional.empty(), Optional.of(CauseEchecOcr.DELAI_DEPASSE)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void un_dossier_valide_apres_sa_lecture_garde_son_nombre_de_champs_en_erreur_d_origine() {
        assertThat(resume(StatutDossier.VALIDE, Optional.of(3), Optional.empty()).champsEnErreur()).contains(3);
    }

    @Test
    void un_dossier_valide_apres_son_echec_garde_sa_cause() {
        assertThat(resume(StatutDossier.VALIDE, Optional.empty(), Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU))
                .causeEchec()).contains(CauseEchecOcr.DOCUMENT_NON_RECONNU);
    }

    @Test
    void un_dossier_valide_a_son_nombre_de_champs_en_erreur_ou_sa_cause_l_un_ou_l_autre() {
        assertThatThrownBy(() -> resume(StatutDossier.VALIDE, Optional.empty(), Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> resume(StatutDossier.VALIDE, Optional.of(0), Optional.of(CauseEchecOcr.DELAI_DEPASSE)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toutes_les_valeurs_sont_obligatoires() {
        assertThatThrownBy(() -> new ResumeDossier(null, LE_19_DECEMBRE, StatutDossier.SOUMIS, Optional.empty(),
                Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ResumeDossier(NUMERO, null, StatutDossier.SOUMIS, Optional.empty(),
                Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ResumeDossier(NUMERO, LE_19_DECEMBRE, null, Optional.empty(),
                Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ResumeDossier(NUMERO, LE_19_DECEMBRE, StatutDossier.SOUMIS, null,
                Optional.empty())).isInstanceOf(NullPointerException.class);
    }
}
