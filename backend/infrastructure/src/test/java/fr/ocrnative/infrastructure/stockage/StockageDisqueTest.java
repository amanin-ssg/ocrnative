package fr.ocrnative.infrastructure.stockage;

import fr.ocrnative.application.port.out.PieceIntrouvable;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockageDisqueTest {

    @TempDir
    Path repertoire;

    @Test
    void le_fichier_est_ecrit_sous_le_nom_de_l_uuid_du_dossier_et_jamais_sous_son_nom_d_origine() throws IOException {
        IdentifiantDossier dossier = new IdentifiantDossier(UUID.fromString("0b0e0f1a-2b3c-4d5e-8f70-112233445566"));
        byte[] contenu = {1, 2, 3};

        ReferenceStockage reference = new StockageDisque(repertoire).stocker(dossier, TypeDocument.JPEG, contenu);

        assertThat(reference.valeur()).isEqualTo("0b0e0f1a-2b3c-4d5e-8f70-112233445566");
        try (var fichiers = Files.list(repertoire)) {
            assertThat(fichiers).containsExactly(repertoire.resolve("0b0e0f1a-2b3c-4d5e-8f70-112233445566"));
        }
        assertThat(Files.readAllBytes(repertoire.resolve(reference.valeur()))).isEqualTo(contenu);
    }

    @Test
    void le_repertoire_est_cree_s_il_n_existe_pas() {
        Path absent = repertoire.resolve("documents");

        new StockageDisque(absent).stocker(IdentifiantDossier.nouveau(), TypeDocument.PNG, new byte[]{9});

        assertThat(absent).isDirectory();
    }

    @Test
    void la_suppression_retire_le_fichier_et_tolere_un_fichier_deja_absent() {
        StockageDisque stockage = new StockageDisque(repertoire);
        ReferenceStockage reference = stockage.stocker(IdentifiantDossier.nouveau(), TypeDocument.PDF, new byte[]{7});

        stockage.supprimer(reference);
        stockage.supprimer(reference);

        assertThat(repertoire.resolve(reference.valeur())).doesNotExist();
    }

    @Test
    void une_reference_qui_n_est_pas_un_uuid_est_refusee_pour_ne_jamais_sortir_du_repertoire() {
        StockageDisque stockage = new StockageDisque(repertoire);

        assertThatThrownBy(() -> stockage.supprimer(new ReferenceStockage("../../etc/passwd.jpg")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void un_fichier_deja_present_pour_ce_dossier_n_est_jamais_ecrase() {
        StockageDisque stockage = new StockageDisque(repertoire);
        IdentifiantDossier dossier = IdentifiantDossier.nouveau();
        stockage.stocker(dossier, TypeDocument.JPEG, new byte[]{1});

        assertThatThrownBy(() -> stockage.stocker(dossier, TypeDocument.JPEG, new byte[]{2}))
                .isInstanceOf(StockageImpossible.class);
        assertThat(repertoire.resolve(dossier.valeur().toString())).hasBinaryContent(new byte[]{1});
    }

    @Test
    void la_piece_stockee_est_relue_a_l_identique() {
        StockageDisque stockage = new StockageDisque(repertoire);
        byte[] contenu = {(byte) 0x89, 'P', 'N', 'G', 0, 1, 2};
        ReferenceStockage reference = stockage.stocker(IdentifiantDossier.nouveau(), TypeDocument.PNG, contenu);

        assertThat(stockage.lire(reference)).isEqualTo(contenu);
    }

    @Test
    void une_piece_absente_du_disque_est_introuvable_sans_que_le_message_donne_le_chemin() {
        ReferenceStockage disparue = new ReferenceStockage(UUID.randomUUID().toString());

        assertThatThrownBy(() -> new StockageDisque(repertoire).lire(disparue))
                .isInstanceOf(PieceIntrouvable.class)
                .hasMessage("Lecture impossible de la pièce " + disparue.valeur())
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void une_piece_illisible_est_introuvable() throws IOException {
        ReferenceStockage reference = new ReferenceStockage(UUID.randomUUID().toString());
        Files.createDirectory(repertoire.resolve(reference.valeur()));

        assertThatThrownBy(() -> new StockageDisque(repertoire).lire(reference)).isInstanceOf(PieceIntrouvable.class);
    }

    @Test
    void la_lecture_refuse_une_reference_qui_n_est_pas_un_uuid() {
        assertThatThrownBy(() -> new StockageDisque(repertoire).lire(new ReferenceStockage("../secret")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
