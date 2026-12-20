package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.SuiviOcr;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.DateDeNaissance;
import fr.ocrnative.domain.identite.DateExpiration;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.LieuDeNaissance;
import fr.ocrnative.domain.identite.NomDUsage;
import fr.ocrnative.domain.identite.NomDeNaissance;
import fr.ocrnative.domain.identite.NumeroDocument;
import fr.ocrnative.domain.identite.Prenoms;
import fr.ocrnative.domain.identite.SaisieDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptateur JDBC du port {@link Dossiers} (pas de JPA).
 */
@Repository
public class DossiersJdbc implements Dossiers {

    private final JdbcClient jdbc;

    public DossiersJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Incrément atomique du compteur de l'année (verrou de ligne de l'upsert), validé aussitôt :
     * un dépôt qui échoue ensuite laisse un trou, accepté.
     */
    @Override
    public NumeroDossier prochainNumero(int annee) {
        int sequence = jdbc.sql("""
                        INSERT INTO compteur_numero_dossier (annee, dernier) VALUES (:annee, 1)
                        ON CONFLICT (annee) DO UPDATE SET dernier = compteur_numero_dossier.dernier + 1
                        RETURNING dernier""")
                .param("annee", annee)
                .query(Integer.class)
                .single();
        return new NumeroDossier(annee, sequence);
    }

    @Override
    public void enregistrer(Dossier dossier) {
        IdentiteDeclaree identite = dossier.identite();
        PieceJointe piece = dossier.piece();
        jdbc.sql("""
                        INSERT INTO dossier (
                            id, annee, sequence, statut, soumis_le,
                            nom_de_naissance_brut, nom_de_naissance, nom_d_usage_brut, nom_d_usage,
                            prenoms_brut, prenoms,
                            date_de_naissance_jour_brut, date_de_naissance_mois_brut, date_de_naissance_annee_brut,
                            date_de_naissance, lieu_de_naissance_brut, lieu_de_naissance,
                            numero_document_brut, numero_document,
                            date_expiration_jour_brut, date_expiration_mois_brut, date_expiration_annee_brut, date_expiration,
                            piece_type, piece_taille, piece_nombre_de_pages, piece_empreinte_sha256, piece_reference)
                        VALUES (
                            :id, :annee, :sequence, :statut, :soumisLe,
                            :nomDeNaissanceBrut, :nomDeNaissance, :nomDUsageBrut, :nomDUsage,
                            :prenomsBrut, :prenoms,
                            :naissanceJour, :naissanceMois, :naissanceAnnee, :dateDeNaissance,
                            :lieuBrut, :lieu, :numeroDocumentBrut, :numeroDocument,
                            :expirationJour, :expirationMois, :expirationAnnee, :dateExpiration,
                            :pieceType, :pieceTaille, :piecePages, :pieceEmpreinte, :pieceReference)""")
                .param("id", dossier.id().valeur())
                .param("annee", dossier.numero().annee())
                .param("sequence", dossier.numero().sequence())
                .param("statut", dossier.statut().name())
                .param("soumisLe", dossier.soumisLe())
                .param("nomDeNaissanceBrut", identite.nomDeNaissance().brute())
                .param("nomDeNaissance", identite.nomDeNaissance().valeur())
                .param("nomDUsageBrut", identite.nomDUsage().map(NomDUsage::brute).orElse(null))
                .param("nomDUsage", identite.nomDUsage().map(NomDUsage::valeur).orElse(null))
                .param("prenomsBrut", identite.prenoms().brute())
                .param("prenoms", identite.prenoms().valeur())
                .param("naissanceJour", identite.dateDeNaissance().brute().jour())
                .param("naissanceMois", identite.dateDeNaissance().brute().mois())
                .param("naissanceAnnee", identite.dateDeNaissance().brute().annee())
                .param("dateDeNaissance", identite.dateDeNaissance().valeur())
                .param("lieuBrut", identite.lieuDeNaissance().brute())
                .param("lieu", identite.lieuDeNaissance().valeur())
                .param("numeroDocumentBrut", identite.numeroDocument().brute())
                .param("numeroDocument", identite.numeroDocument().valeur())
                .param("expirationJour", identite.dateExpiration().brute().jour())
                .param("expirationMois", identite.dateExpiration().brute().mois())
                .param("expirationAnnee", identite.dateExpiration().brute().annee())
                .param("dateExpiration", identite.dateExpiration().valeur())
                .param("pieceType", piece.type().name())
                .param("pieceTaille", piece.taille())
                .param("piecePages", piece.nombreDePages())
                .param("pieceEmpreinte", piece.empreinte().sha256())
                .param("pieceReference", piece.reference().valeur())
                .update();
    }

    @Override
    public Optional<Dossier> parNumero(NumeroDossier numero) {
        return jdbc.sql("SELECT * FROM dossier WHERE annee = :annee AND sequence = :sequence")
                .param("annee", numero.annee())
                .param("sequence", numero.sequence())
                .query(DossiersJdbc::dossier)
                .optional();
    }

    private static Dossier dossier(ResultSet ligne, int numeroLigne) throws SQLException {
        String nomDUsageBrut = ligne.getString("nom_d_usage_brut");
        Optional<NomDUsage> nomDUsage = Optional.ofNullable(ligne.getString("nom_d_usage"))
                .map(valeur -> NomDUsage.reconstituer(nomDUsageBrut, valeur));
        IdentiteDeclaree identite = new IdentiteDeclaree(
                NomDeNaissance.reconstituer(ligne.getString("nom_de_naissance_brut"), ligne.getString("nom_de_naissance")),
                nomDUsage,
                Prenoms.reconstituer(ligne.getString("prenoms_brut"), ligne.getString("prenoms")),
                DateDeNaissance.reconstituer(date(ligne, "date_de_naissance"), ligne.getObject("date_de_naissance", LocalDate.class)),
                LieuDeNaissance.reconstituer(ligne.getString("lieu_de_naissance_brut"), ligne.getString("lieu_de_naissance")),
                NumeroDocument.reconstituer(ligne.getString("numero_document_brut"), ligne.getString("numero_document")),
                DateExpiration.reconstituer(date(ligne, "date_expiration"), ligne.getObject("date_expiration", LocalDate.class)));
        PieceJointe piece = new PieceJointe(
                TypeDocument.valueOf(ligne.getString("piece_type")),
                ligne.getLong("piece_taille"),
                ligne.getInt("piece_nombre_de_pages"),
                new Empreinte(ligne.getString("piece_empreinte_sha256")),
                new ReferenceStockage(ligne.getString("piece_reference")));
        LocalDate soumisLe = ligne.getObject("soumis_le", LocalDate.class);
        // Provisoire jusqu'à la persistance du suivi de lecture (#82) : seul le statut SOUMIS existe en base,
        // et un dossier déjà déposé est prêt pour son premier essai. Tout autre statut est refusé plutôt que
        // ramené à SOUMIS, au cas où le traitement (#81) écrirait d'autres statuts avant #82.
        String statut = ligne.getString("statut");
        if (!StatutDossier.SOUMIS.name().equals(statut)) {
            throw new IllegalStateException("Relecture du statut " + statut + " pas encore prise en charge (#82)");
        }
        return new Dossier(
                new IdentifiantDossier(ligne.getObject("id", UUID.class)),
                new NumeroDossier(ligne.getInt("annee"), ligne.getInt("sequence")),
                soumisLe,
                identite,
                piece,
                SuiviOcr.premierEssai(soumisLe.atStartOfDay(Horloge.PARIS).toInstant()));
    }

    @Override
    public List<Dossier> reserverPourLecture(Instant maintenant, int lot) {
        throw new UnsupportedOperationException("#82");
    }

    @Override
    public List<Dossier> lecturesCommenceesAvant(Instant limite) {
        throw new UnsupportedOperationException("#82");
    }

    @Override
    public boolean enregistrerIssueDeLecture(Dossier dossier) {
        throw new UnsupportedOperationException("#82");
    }

    private static SaisieDate date(ResultSet ligne, String colonne) throws SQLException {
        return new SaisieDate(ligne.getString(colonne + "_jour_brut"), ligne.getString(colonne + "_mois_brut"),
                ligne.getString(colonne + "_annee_brut"));
    }
}
