package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-10.1 (#103) : consultation de la liste des dossiers par l'agent. */
class ConsultationDesDossiersTest {

    private static final LocalDate LE_19_DECEMBRE = LocalDate.of(2026, 12, 19);
    private static final ResumeDossier ECHEC = new ResumeDossier(new NumeroDossier(2026, 1), LE_19_DECEMBRE,
            StatutDossier.OCR_ECHEC, Optional.empty(), Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU));
    private static final ResumeDossier TROIS_ERREURS = new ResumeDossier(new NumeroDossier(2026, 3), LE_19_DECEMBRE,
            StatutDossier.OCR_TERMINE, Optional.of(3), Optional.empty());

    /** Faux port de lecture : garde les filtres demandés et renvoie la liste préparée. */
    private final List<Optional<StatutDossier>> filtresDemandes = new ArrayList<>();
    private List<ResumeDossier> enBase = List.of(TROIS_ERREURS, ECHEC);
    private final ResumesDossiers resumes = statut -> {
        filtresDemandes.add(statut);
        return statut.map(filtre -> enBase.stream().filter(resume -> resume.statut() == filtre).toList()).orElse(enBase);
    };

    private final ConsultationDesDossiers consultation = new ConsultationDesDossiers(resumes);

    @Test
    void sans_filtre_tous_les_dossiers_sont_renvoyes_dans_l_ordre_du_port() {
        assertThat(consultation.consulter(Optional.empty())).containsExactly(TROIS_ERREURS, ECHEC);
        assertThat(filtresDemandes).containsExactly(Optional.empty());
    }

    @Test
    void le_filtre_sur_un_statut_est_confie_au_port() {
        assertThat(consultation.consulter(Optional.of(StatutDossier.OCR_ECHEC))).containsExactly(ECHEC);
        assertThat(filtresDemandes).containsExactly(Optional.of(StatutDossier.OCR_ECHEC));
    }

    @Test
    void aucun_dossier_donne_une_liste_vide() {
        enBase = List.of();

        assertThat(consultation.consulter(Optional.empty())).isEmpty();
    }

    @Test
    void le_filtre_et_le_port_sont_obligatoires() {
        assertThatThrownBy(() -> consultation.consulter(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConsultationDesDossiers(null)).isInstanceOf(NullPointerException.class);
    }
}
