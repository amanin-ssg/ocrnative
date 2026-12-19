package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.LectureOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Contrat du port {@link OcrProvider}, rejoué sur chaque adaptateur : le faux fournisseur ({@code OcrFacticeContratTest})
 * et l'adaptateur de la vraie IA (#13). Une sous-classe fournit l'adaptateur et son jeu de cas ; les règles
 * s'exécutent sans rien réécrire.
 *
 * <p>Règles : un document lisible donne sa lecture, les 6 champs renseignés ; un document qui n'est pas une CNI donne
 * {@code DOCUMENT_NON_RECONNU} ; un contenu vide, ou dont les octets ne sont pas du type annoncé, donne un échec ;
 * aucune exception n'est jamais levée ; chaque réponse arrive dans le délai maximal déclaré ; et, si la sous-classe
 * fournit un adaptateur branché sur un fournisseur muet, celui-ci coupe lui-même et rend {@code DELAI_DEPASSE}.
 *
 * <p>Un fichier à la bonne signature mais au corps abîmé n'est pas couvert : le dépôt le refuse déjà
 * ({@code FICHIER_ILLISIBLE}, #57), il n'atteint jamais l'OCR.
 *
 * <p>Le délai est vérifié par {@code assertTimeoutPreemptively}, qui exécute l'appel dans un autre thread : un
 * adaptateur qui dépend d'un {@code ThreadLocal} (MDC, transaction) s'y comportera autrement qu'en production.
 * L'adaptateur réel (#13) rejoue ce contrat contre un bouchon HTTP (WireMock ou équivalent), jamais contre l'API
 * réelle en CI.
 */
public abstract class OcrProviderContrat {

    /** L'adaptateur à vérifier. */
    protected abstract OcrProvider adaptateur();

    /** Un document que l'adaptateur sait lire. */
    protected abstract DocumentALire documentLisible();

    /** La lecture attendue pour {@link #documentLisible()}. */
    protected abstract LectureOcr.Reussie lectureAttendue();

    /** Un document bien formé qui n'est pas une CNI nouveau format (une facture, par exemple). */
    protected abstract DocumentALire documentQuiNEstPasUneCni();

    /** Délai maximal déclaré par l'adaptateur pour une lecture. */
    protected abstract Duration delaiMaximal();

    /**
     * Le même adaptateur, branché sur un fournisseur qui ne répond jamais (bouchon HTTP muet, par exemple).
     * Vide par défaut : le faux fournisseur n'appelle personne.
     */
    protected Optional<OcrProvider> adaptateurSurFournisseurMuet() {
        return Optional.empty();
    }

    protected static DocumentALire document(TypeDocument type, byte[] contenu) {
        return new DocumentALire(type, contenu);
    }

    @Test
    public void un_document_lisible_donne_sa_lecture_avec_les_6_champs() {
        LectureOcr lecture = lire(documentLisible());

        assertThat(lecture).isEqualTo(lectureAttendue());
        assertThat(lecture).isInstanceOfSatisfying(LectureOcr.Reussie.class, reussie -> {
            var champs = reussie.champs();
            assertThat(List.of(champs.nomDeNaissance(), champs.prenoms(), champs.dateDeNaissance(),
                    champs.lieuDeNaissance(), champs.numeroDocument(), champs.dateExpiration())).doesNotContainNull();
        });
    }

    @Test
    public void un_document_qui_n_est_pas_une_cni_n_est_pas_reconnu() {
        assertThat(lire(documentQuiNEstPasUneCni()))
                .isEqualTo(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
    }

    @Test
    public void un_contenu_vide_ou_d_un_autre_type_donne_un_echec() {
        for (DocumentALire illisible : contenusVidesOuDUnAutreType()) {
            assertThat(lire(illisible)).as("lecture de %s", illisible).isInstanceOf(LectureOcr.Echouee.class);
        }
    }

    @Test
    public void le_port_ne_leve_jamais_d_exception() {
        for (DocumentALire document : tousLesDocuments()) {
            assertThatCode(() -> adaptateur().lire(document)).as("lecture de %s", document)
                    .doesNotThrowAnyException();
        }
    }

    @Test
    public void la_reponse_arrive_dans_le_delai_declare() {
        for (DocumentALire document : tousLesDocuments()) {
            assertTimeoutPreemptively(delaiMaximal(), () -> adaptateur().lire(document), () -> "lecture de " + document
                    + " au-delà de " + delaiMaximal());
        }
    }

    /** Des octets sans signature, annoncés sous chacun des types acceptés. */
    @ParameterizedTest
    @EnumSource(TypeDocument.class)
    public void des_octets_sans_signature_annonces_sous_chaque_type_donnent_un_echec(TypeDocument type) {
        assertThat(lire(document(type, octetsSansSignature()))).isInstanceOf(LectureOcr.Echouee.class);
    }

    @Test
    public void un_fournisseur_muet_donne_delai_depasse_dans_le_delai() {
        adaptateurSurFournisseurMuet().ifPresent(surFournisseurMuet -> {
            LectureOcr lecture = assertTimeoutPreemptively(delaiMaximal(),
                    () -> appel(() -> surFournisseurMuet.lire(documentLisible())),
                    () -> "l'adaptateur ne coupe pas un fournisseur muet en " + delaiMaximal());
            assertThat(lecture).isEqualTo(new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE));
        });
    }

    private LectureOcr lire(DocumentALire document) {
        return appel(() -> adaptateur().lire(document));
    }

    /** Une exception ici fait échouer la règle (le port ne doit jamais en lever) avec un message clair. */
    private static LectureOcr appel(Supplier<LectureOcr> lecture) {
        try {
            return lecture.get();
        } catch (RuntimeException exception) {
            throw new AssertionError("Le port OCR ne doit jamais lever d'exception : " + exception, exception);
        }
    }

    private List<DocumentALire> contenusVidesOuDUnAutreType() {
        return List.of(document(TypeDocument.PNG, new byte[0]), document(TypeDocument.JPEG, new byte[0]),
                document(TypeDocument.PDF, new byte[0]), document(TypeDocument.PNG, octetsSansSignature()),
                document(TypeDocument.PDF, octetsSansSignature()));
    }

    private List<DocumentALire> tousLesDocuments() {
        return Stream.concat(Stream.of(documentLisible(), documentQuiNEstPasUneCni()),
                contenusVidesOuDUnAutreType().stream()).toList();
    }

    /** Octets déterministes (graine fixe) qui ne commencent par aucune signature JPEG, PNG ou PDF. */
    private static byte[] octetsSansSignature() {
        byte[] octets = new byte[2048];
        new Random(42).nextBytes(octets);
        octets[0] = 'X';
        return octets;
    }
}
