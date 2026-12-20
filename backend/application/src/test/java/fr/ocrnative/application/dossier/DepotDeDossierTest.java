package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DemandeDepot;
import fr.ocrnative.application.port.in.ResultatDepot;
import fr.ocrnative.application.port.out.AnalyseDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.AnalyseFichier;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TailleMaximale;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DepotDeDossierTest {

    private static final Horloge LE_19_DECEMBRE_2026 = () -> Instant.parse("2026-12-19T12:00:00Z");
    private static final int TROIS_MO = 3 * 1024 * 1024;
    private static final Analyse JPEG_LISIBLE = new Analyse(Optional.of(TypeDocument.JPEG), new AnalyseFichier(true, 1));
    private static final Analyse PDF_DE_2_PAGES = new Analyse(Optional.of(TypeDocument.PDF), new AnalyseFichier(true, 2));

    /** Résultat simulé des deux temps de l'analyse : signature, puis lisibilité et pages. */
    private record Analyse(Optional<TypeDocument> type, AnalyseFichier complete) {
    }

    private final DossiersEnMemoire dossiers = new DossiersEnMemoire();
    private final StockageEnMemoire stockage = new StockageEnMemoire();
    /** Analyse simulée : le résultat est choisi par la taille du fichier. */
    private final Map<Integer, Analyse> analyses = new HashMap<>();
    private final AnalyseDocument analyseDocument = new AnalyseDocument() {
        @Override
        public Optional<TypeDocument> detecterType(byte[] contenu) {
            return analyses.getOrDefault(contenu.length, JPEG_LISIBLE).type();
        }

        @Override
        public AnalyseFichier analyser(byte[] contenu, TypeDocument type) {
            return analyses.getOrDefault(contenu.length, JPEG_LISIBLE).complete();
        }
    };
    private final DepotDeDossier depot = new DepotDeDossier(dossiers, stockage, analyseDocument, LE_19_DECEMBRE_2026,
            TailleMaximale.PAR_DEFAUT);

    private static SaisieIdentite identiteValide() {
        return new SaisieIdentite(" Dupont ", null, "Marie", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "ab12 cd345", new SaisieDate("03", "05", "2033"));
    }

    private static SaisieIdentite prenomsVides() {
        SaisieIdentite valide = identiteValide();
        return new SaisieIdentite(valide.nomDeNaissance(), null, "", valide.dateDeNaissance(), valide.lieuDeNaissance(),
                valide.numeroDocument(), valide.dateExpiration());
    }

    @Test
    void une_identite_valide_et_un_jpeg_lisible_de_3_mo_creent_un_dossier_soumis() {
        byte[] jpeg = new byte[TROIS_MO];

        ResultatDepot resultat = depot.deposer(new DemandeDepot(identiteValide(), jpeg));

        assertThat(resultat).isEqualTo(new ResultatDepot.Depose(new NumeroDossier(2026, 1)));
        assertThat(dossiers.enregistres).singleElement().satisfies(dossier -> {
            assertThat(dossier.numero().valeur()).matches("OCR-2026-\\d{6}");
            assertThat(dossier.statut()).isEqualTo(StatutDossier.SOUMIS);
            assertThat(dossier.soumisLe()).isEqualTo(LocalDate.of(2026, 12, 19));
            assertThat(dossier.identite().nomDeNaissance().brute()).isEqualTo(" Dupont ");
            assertThat(dossier.identite().nomDeNaissance().valeur()).isEqualTo("Dupont");
            assertThat(dossier.identite().numeroDocument().valeur()).isEqualTo("AB12CD345");
            assertThat(dossier.piece().type()).isEqualTo(TypeDocument.JPEG);
            assertThat(dossier.piece().taille()).isEqualTo(TROIS_MO);
            assertThat(dossier.piece().empreinte()).isEqualTo(Empreinte.de(jpeg));
            assertThat(stockage.fichiers).containsOnlyKeys(dossier.piece().reference());
        });
    }

    @Test
    void le_fichier_est_stocke_sous_l_identifiant_du_dossier() {
        depot.deposer(new DemandeDepot(identiteValide(), new byte[10]));

        Dossier dossier = dossiers.enregistres.getFirst();
        assertThat(dossier.piece().reference().valeur()).isEqualTo(dossier.id().valeur().toString());
    }

    static Stream<Arguments> piecesRefusees() {
        return Stream.of(
                Arguments.of("aucun fichier", null, JPEG_LISIBLE, CodeErreur.FICHIER_OBLIGATOIRE),
                Arguments.of("fichier vide", new byte[0], JPEG_LISIBLE, CodeErreur.FICHIER_ILLISIBLE),
                Arguments.of("carte.jpg contenant un .exe", new byte[20],
                        new Analyse(Optional.empty(), new AnalyseFichier(false, 0)), CodeErreur.FORMAT_NON_ACCEPTE),
                Arguments.of("JPEG de 10 Mo + 1 octet", new byte[10 * 1024 * 1024 + 1], JPEG_LISIBLE, CodeErreur.FICHIER_TROP_LOURD),
                Arguments.of("PDF de 2 pages", new byte[30], PDF_DE_2_PAGES, CodeErreur.PDF_PLUSIEURS_PAGES),
                Arguments.of("PDF tronqué", new byte[40],
                        new Analyse(Optional.of(TypeDocument.PDF), new AnalyseFichier(false, 0)), CodeErreur.FICHIER_ILLISIBLE));
    }

    @ParameterizedTest(name = "{0} → {3}")
    @MethodSource("piecesRefusees")
    void une_piece_refusee_ne_cree_rien(String cas, byte[] fichier, Analyse analyse, CodeErreur code) {
        if (fichier != null) {
            analyses.put(fichier.length, analyse);
        }

        ResultatDepot resultat = depot.deposer(new DemandeDepot(identiteValide(), fichier));

        assertThat(resultat).isEqualTo(new ResultatDepot.Refuse(List.of(new ErreurDeSaisie(Champ.FICHIER, code))));
        assertRienNEstCree();
    }

    @Test
    void les_erreurs_d_identite_et_de_piece_sont_renvoyees_ensemble() {
        analyses.put(30, PDF_DE_2_PAGES);

        ResultatDepot resultat = depot.deposer(new DemandeDepot(prenomsVides(), new byte[30]));

        assertThat(((ResultatDepot.Refuse) resultat).erreurs()).containsExactly(
                new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.OBLIGATOIRE),
                new ErreurDeSaisie(Champ.FICHIER, CodeErreur.PDF_PLUSIEURS_PAGES));
        assertRienNEstCree();
    }

    @Test
    void une_identite_fautive_avec_une_piece_conforme_ne_cree_rien() {
        ResultatDepot resultat = depot.deposer(new DemandeDepot(prenomsVides(), new byte[10]));

        assertThat(((ResultatDepot.Refuse) resultat).erreurs())
                .containsExactly(new ErreurDeSaisie(Champ.PRENOMS, CodeErreur.OBLIGATOIRE));
        assertRienNEstCree();
    }

    @Test
    void le_dossier_suivant_le_041_de_2026_porte_le_numero_000042() {
        dossiers.dernierNumero(new NumeroDossier(2026, 41));

        ResultatDepot resultat = depot.deposer(new DemandeDepot(identiteValide(), new byte[10]));

        assertThat(((ResultatDepot.Depose) resultat).numero().valeur()).isEqualTo("OCR-2026-000042");
    }

    @Test
    void si_l_enregistrement_echoue_apres_le_stockage_le_fichier_est_supprime_et_l_erreur_remontee() {
        IllegalStateException panne = new IllegalStateException("base indisponible");
        dossiers.panneAEnregistrement = panne;

        assertThatThrownBy(() -> depot.deposer(new DemandeDepot(identiteValide(), new byte[10]))).isSameAs(panne);
        assertThat(stockage.fichiers).isEmpty();
    }

    private void assertRienNEstCree() {
        assertThat(dossiers.enregistres).isEmpty();
        assertThat(dossiers.numerosReserves).isZero();
        assertThat(stockage.fichiers).isEmpty();
    }
}
