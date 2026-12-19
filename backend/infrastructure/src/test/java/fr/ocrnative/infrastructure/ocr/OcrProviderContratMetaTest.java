package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Le contrat détecte un adaptateur fautif : sinon, il pourrait passer sur n'importe quoi.
 */
class OcrProviderContratMetaTest {

    private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] CNI = Arrays.copyOf(SIGNATURE_PNG, 20);
    private static final byte[] FACTURE = Arrays.copyOf(SIGNATURE_PNG, 30);

    private static final LectureOcr.Reussie LECTURE = new LectureOcr.Reussie(new ChampsLus(ValeurLue.lue("DUPONT"),
            ValeurLue.lue("HELENE"), ValeurLue.lue("14 07 1990"), ValeurLue.absente(), ValeurLue.lue("AB12CD345"),
            ValeurLue.illisible()));

    /** Lit la CNI et reconnaît la facture, mais lève une exception sur tout autre contenu (vide, autre type). */
    private static final OcrProvider QUI_LEVE_UNE_EXCEPTION = document -> {
        if (Arrays.equals(document.contenu(), CNI)) {
            return LECTURE;
        }
        if (Arrays.equals(document.contenu(), FACTURE)) {
            return new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);
        }
        throw new IllegalStateException("contenu d'un autre type");
    };

    /** Répond juste, mais trop lentement. */
    private static final OcrProvider TROP_LENT = document -> {
        try {
            Thread.sleep(Duration.ofSeconds(2));
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
        }
        return QUI_LEVE_UNE_EXCEPTION.lire(new DocumentALire(TypeDocument.PNG, CNI));
    };

    /** Prend une facture pour une CNI. */
    private static final OcrProvider CREDULE = document -> LECTURE;

    /** Ne coupe pas lui-même un fournisseur muet : il attend au-delà de son délai déclaré. */
    private static final OcrProvider SANS_COUPURE = document -> {
        try {
            Thread.sleep(Duration.ofSeconds(2));
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
        }
        return new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE);
    };

    /** Coupe à temps, mais annonce la mauvaise cause. */
    private static final OcrProvider MAUVAISE_CAUSE = document -> new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);

    private static OcrProviderContrat contratSur(OcrProvider adaptateur) {
        return contratSur(adaptateur, null);
    }

    private static OcrProviderContrat contratSur(OcrProvider adaptateur, OcrProvider surFournisseurMuet) {
        return new OcrProviderContrat() {
            @Override
            protected Optional<OcrProvider> adaptateurSurFournisseurMuet() {
                return Optional.ofNullable(surFournisseurMuet);
            }

            @Override
            protected OcrProvider adaptateur() {
                return adaptateur;
            }

            @Override
            protected DocumentALire documentLisible() {
                return document(TypeDocument.PNG, CNI);
            }

            @Override
            protected LectureOcr.Reussie lectureAttendue() {
                return LECTURE;
            }

            @Override
            protected DocumentALire documentQuiNEstPasUneCni() {
                return document(TypeDocument.PNG, FACTURE);
            }

            @Override
            protected Duration delaiMaximal() {
                return Duration.ofMillis(500);
            }
        };
    }

    @Test
    void un_adaptateur_qui_leve_une_exception_sur_un_contenu_d_un_autre_type_est_detecte() {
        assertThatThrownBy(() -> contratSur(QUI_LEVE_UNE_EXCEPTION).le_port_ne_leve_jamais_d_exception())
                .isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> contratSur(QUI_LEVE_UNE_EXCEPTION).un_contenu_vide_ou_d_un_autre_type_donne_un_echec())
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void un_adaptateur_trop_lent_est_detecte() {
        assertThatThrownBy(() -> contratSur(TROP_LENT).la_reponse_arrive_dans_le_delai_declare())
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void un_adaptateur_qui_prend_tout_document_pour_une_cni_est_detecte() {
        assertThatThrownBy(() -> contratSur(CREDULE).un_document_qui_n_est_pas_une_cni_n_est_pas_reconnu())
                .isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> contratSur(CREDULE).un_contenu_vide_ou_d_un_autre_type_donne_un_echec())
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void un_adaptateur_qui_ne_coupe_pas_un_fournisseur_muet_est_detecte() {
        assertThatThrownBy(() -> contratSur(CREDULE, SANS_COUPURE).un_fournisseur_muet_donne_delai_depasse_dans_le_delai())
                .isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> contratSur(CREDULE, MAUVAISE_CAUSE).un_fournisseur_muet_donne_delai_depasse_dans_le_delai())
                .isInstanceOf(AssertionError.class);
    }
}
