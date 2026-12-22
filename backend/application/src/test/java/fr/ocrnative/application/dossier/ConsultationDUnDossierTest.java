package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.saisie.Champ;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-11.1 (#114) : consultation du détail d'un dossier par l'agent. */
class ConsultationDUnDossierTest {

    private static final NumeroDossier CONNU = new NumeroDossier(2026, 4);
    private static final DetailDossier SOUMIS = new DetailDossier(CONNU, LocalDate.of(2026, 12, 20),
            StatutDossier.SOUMIS, Optional.empty(), TypeDocument.JPEG, Optional.empty(), List.of(
            new DetailDossier.ChampSaisi(Champ.NOM_DE_NAISSANCE, "Dupont"),
            new DetailDossier.ChampSaisi(Champ.PRENOMS, "Hélène, Louise"),
            new DetailDossier.ChampSaisi(Champ.DATE_DE_NAISSANCE, "14/07/1990"),
            new DetailDossier.ChampSaisi(Champ.LIEU_DE_NAISSANCE, "Lyon (69)"),
            new DetailDossier.ChampSaisi(Champ.NUMERO_DOCUMENT, "AB12CD345"),
            new DetailDossier.ChampSaisi(Champ.DATE_EXPIRATION, "03/05/2033")), Optional.empty());

    /** Faux port de lecture : garde les numéros demandés. */
    private final List<NumeroDossier> demandes = new ArrayList<>();
    private final DetailsDossiers details = numero -> {
        demandes.add(numero);
        return Optional.ofNullable(Map.of(CONNU, SOUMIS).get(numero));
    };

    private final ConsultationDUnDossier consultation = new ConsultationDUnDossier(details);

    @Test
    void le_detail_d_un_dossier_connu_vient_du_port_de_lecture() {
        assertThat(consultation.consulter(CONNU)).contains(SOUMIS);
        assertThat(demandes).containsExactly(CONNU);
    }

    @Test
    void un_numero_inconnu_donne_un_dossier_inconnu() {
        assertThat(consultation.consulter(new NumeroDossier(2026, 999))).isEmpty();
    }

    @Test
    void une_panne_du_port_n_est_pas_un_dossier_inconnu() {
        ConsultationDUnDossier enPanne = new ConsultationDUnDossier(numero -> {
            throw new IllegalStateException("base indisponible");
        });

        assertThatThrownBy(() -> enPanne.consulter(CONNU)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void le_numero_et_le_port_sont_obligatoires() {
        assertThatThrownBy(() -> consultation.consulter(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConsultationDUnDossier(null)).isInstanceOf(NullPointerException.class);
    }
}
