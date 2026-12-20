package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.dossier.DepotDeDossier;
import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TailleMaximale;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.stockage.StockageDisque;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Chaque test travaille sur sa propre année : la base est partagée par tous les tests d'intégration.
 */
@IntegrationTest
class DossiersJdbcIT {

    @Autowired
    private DossiersJdbc dossiers;

    @TempDir
    Path documents;

    private static SaisieIdentite saisie() {
        return new SaisieIdentite("  Le   Gall ", " Martin ", "Marie,  Louise", new SaisieDate(" 14", "7", "1990"),
                "Paris 15e (75)", "ab12 cd345", new SaisieDate("03", "05", "2036"));
    }

    private static IdentiteDeclaree identite(int annee) {
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie(), () -> Instant.parse(annee + "-01-02T12:00:00Z"))).identite();
    }

    private static Dossier dossier(NumeroDossier numero) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PDF, 12_345, 1, new Empreinte("c".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        return Dossier.soumettre(id, numero, Instant.parse(numero.annee() + "-01-02T12:00:00Z"), identite(numero.annee()), piece);
    }

    @Test
    void le_dossier_est_relu_tel_qu_enregistre() {
        Dossier dossier = dossier(dossiers.prochainNumero(2030));

        dossiers.enregistrer(dossier);

        // Le suivi de lecture n'est pas encore persisté (#82) : relu, le dossier est SOUMIS, prêt pour son 1er essai.
        assertThat(dossiers.parNumero(dossier.numero())).hasValueSatisfying(relu -> {
            assertThat(relu).usingRecursiveComparison().ignoringFields("ocr").isEqualTo(dossier);
            assertThat(relu.statut()).isEqualTo(StatutDossier.SOUMIS);
            assertThat(relu.ocr().essais()).isZero();
        });
    }

    @Test
    void un_numero_inconnu_ne_donne_aucun_dossier() {
        assertThat(dossiers.parNumero(new NumeroDossier(2030, 999_999))).isEmpty();
    }

    @Test
    void les_numeros_se_suivent_par_annee_et_repartent_a_000001_chaque_annee() {
        assertThat(dossiers.prochainNumero(2031)).isEqualTo(new NumeroDossier(2031, 1));
        assertThat(dossiers.prochainNumero(2031)).isEqualTo(new NumeroDossier(2031, 2));
        assertThat(dossiers.prochainNumero(2032)).isEqualTo(new NumeroDossier(2032, 1));
    }

    @Test
    void un_numero_reserve_par_un_depot_echoue_laisse_un_trou_accepte() {
        dossiers.prochainNumero(2033);
        Dossier suivant = dossier(dossiers.prochainNumero(2033));

        dossiers.enregistrer(suivant);

        assertThat(suivant.numero()).isEqualTo(new NumeroDossier(2033, 2));
        assertThat(dossiers.parNumero(new NumeroDossier(2033, 1))).isEmpty();
    }

    @Test
    void deux_dossiers_ne_peuvent_pas_porter_le_meme_numero() {
        NumeroDossier numero = dossiers.prochainNumero(2034);
        dossiers.enregistrer(dossier(numero));

        assertThatThrownBy(() -> dossiers.enregistrer(dossier(numero))).isInstanceOf(RuntimeException.class);
    }

    @Test
    void vingt_depots_reussis_en_parallele_ont_des_numeros_distincts_et_consecutifs() throws Exception {
        DepotDeDossier depot = new DepotDeDossier(dossiers, new StockageDisque(documents), new AnalysePdfBox(),
                () -> Instant.parse("2035-06-01T12:00:00Z"), TailleMaximale.PAR_DEFAUT);
        byte[] png = png();
        Callable<ResultatDepot> unDepot = () -> depot.deposer(new DemandeDepot(saisie(), png));

        List<NumeroDossier> numeros;
        try (ExecutorService executeur = Executors.newFixedThreadPool(20)) {
            List<Future<ResultatDepot>> resultats = executeur.invokeAll(IntStream.range(0, 20).mapToObj(i -> unDepot).toList());
            numeros = resultats.stream().map(DossiersJdbcIT::numero).toList();
        }

        assertThat(numeros).extracting(NumeroDossier::sequence)
                .containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, 20).boxed().toList());
        assertThat(numeros).allSatisfy(numero -> assertThat(dossiers.parNumero(numero)).isPresent());
    }

    private static NumeroDossier numero(Future<ResultatDepot> resultat) {
        try {
            return ((ResultatDepot.Depose) resultat.get()).numero();
        } catch (Exception echec) {
            throw new AssertionError(echec);
        }
    }

    private static byte[] png() throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", sortie);
        return sortie.toByteArray();
    }
}
