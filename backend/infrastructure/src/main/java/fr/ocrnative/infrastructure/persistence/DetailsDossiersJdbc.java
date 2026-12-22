package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.DetailDossier.ChampSaisi;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.application.port.out.PieceStockee;
import fr.ocrnative.application.port.out.PiecesDossiers;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptateur JDBC des ports {@link DetailsDossiers} (#114) et {@link PiecesDossiers} (#116).
 * <p>
 * Détail : une requête pour le dossier, une pour sa comparaison, une pour ses valeurs retenues s'il est validé (#134). La comparaison est relue telle qu'elle a été écrite
 * dans comparaison_champ (#94), sans recalcul : c'est la trace de ce que l'agent a vu, même si les règles de
 * normalisation ont changé depuis (#9). Pièce : une requête, qui ne lit que le type et la référence de stockage.
 */
@Repository
public class DetailsDossiersJdbc implements DetailsDossiers, PiecesDossiers {

    /** Format des dates saisies, celui du formulaire et de la comparaison (#93). */
    private static final DateTimeFormatter JJ_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private final JdbcClient jdbc;

    public DetailsDossiersJdbc(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
    }

    @Override
    public Optional<DetailDossier> detail(NumeroDossier numero) {
        Objects.requireNonNull(numero, "numero");
        return jdbc.sql("""
                        SELECT id, annee, sequence, soumis_le, statut, cause_echec_ocr, piece_type, nom_d_usage,
                               nom_de_naissance, prenoms, date_de_naissance, lieu_de_naissance, numero_document,
                               date_expiration, valide_le
                        FROM dossier
                        WHERE annee = :annee AND sequence = :sequence""")
                .param("annee", numero.annee())
                .param("sequence", numero.sequence())
                .query((ligne, numeroLigne) -> ligne(ligne))
                .optional()
                .map(this::complet);
    }

    @Override
    public Optional<PieceStockee> piece(NumeroDossier numero) {
        Objects.requireNonNull(numero, "numero");
        return jdbc.sql("SELECT piece_type, piece_reference FROM dossier WHERE annee = :annee AND sequence = :sequence")
                .param("annee", numero.annee())
                .param("sequence", numero.sequence())
                .query((ligne, numeroLigne) -> new PieceStockee(TypeDocument.valueOf(ligne.getString("piece_type")),
                        new ReferenceStockage(ligne.getString("piece_reference"))))
                .optional();
    }

    /**
     * Ligne du dossier, avec son identifiant interne pour lire sa comparaison et ses valeurs retenues. Le détail n'est
     * construit qu'une fois complet, ses invariants liant le statut à la comparaison et à la validation.
     */
    private record LigneDossier(UUID id, NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                                Optional<CauseEchecOcr> causeEchec, TypeDocument typePiece, Optional<String> nomDUsage,
                                List<ChampSaisi> saisies, Optional<Instant> valideLe) {
    }

    /**
     * Ajoute la comparaison d'un dossier lu (OCR_TERMINE, ou VALIDE après sa lecture) et la validation d'un dossier
     * VALIDE. Un dossier validé après son échec n'a pas de comparaison.
     */
    private DetailDossier complet(LigneDossier ligne) {
        Optional<ComparaisonIdentite> comparaison = switch (ligne.statut()) {
            case OCR_TERMINE -> comparaison(ligne.id());
            case VALIDE -> ligne.causeEchec().isPresent() ? Optional.empty() : comparaison(ligne.id());
            default -> Optional.empty();
        };
        Optional<DetailDossier.Validation> validation = ligne.valideLe()
                .map(valideLe -> new DetailDossier.Validation(valideLe, valeursRetenues(ligne.id())));
        return new DetailDossier(ligne.numero(), ligne.deposeLe(), ligne.statut(), ligne.causeEchec(),
                ligne.typePiece(), ligne.nomDUsage(), ligne.saisies(), comparaison, validation);
    }

    private static LigneDossier ligne(ResultSet ligne) throws SQLException {
        return new LigneDossier(ligne.getObject("id", UUID.class),
                new NumeroDossier(ligne.getInt("annee"), ligne.getInt("sequence")),
                ligne.getObject("soumis_le", LocalDate.class), StatutDossier.valueOf(ligne.getString("statut")),
                Optional.ofNullable(ligne.getString("cause_echec_ocr")).map(CauseEchecOcr::valueOf),
                TypeDocument.valueOf(ligne.getString("piece_type")),
                Optional.ofNullable(ligne.getString("nom_d_usage")),
                List.of(new ChampSaisi(Champ.NOM_DE_NAISSANCE, ligne.getString("nom_de_naissance")),
                        new ChampSaisi(Champ.PRENOMS, ligne.getString("prenoms")),
                        new ChampSaisi(Champ.DATE_DE_NAISSANCE, date(ligne, "date_de_naissance")),
                        new ChampSaisi(Champ.LIEU_DE_NAISSANCE, ligne.getString("lieu_de_naissance")),
                        new ChampSaisi(Champ.NUMERO_DOCUMENT, ligne.getString("numero_document")),
                        new ChampSaisi(Champ.DATE_EXPIRATION, date(ligne, "date_expiration"))),
                Optional.ofNullable(ligne.getObject("valide_le", OffsetDateTime.class)).map(OffsetDateTime::toInstant));
    }

    private static String date(ResultSet ligne, String colonne) throws SQLException {
        return JJ_MM_AAAA.format(ligne.getObject(colonne, LocalDate.class));
    }

    /** Un dossier lu avant #94 n'a pas encore de comparaison : il en reste sans jusqu'au rattrapage. */
    private Optional<ComparaisonIdentite> comparaison(UUID id) {
        List<ComparaisonChamp> champs = jdbc.sql("""
                        SELECT champ, valeur_saisie, valeur_lue, motif
                        FROM comparaison_champ
                        WHERE dossier_id = :id
                        ORDER BY ordre""")
                .param("id", id)
                .query((colonnes, numeroLigne) -> new ComparaisonChamp(Champ.depuisCle(colonnes.getString("champ")),
                        colonnes.getString("valeur_saisie"), Optional.ofNullable(colonnes.getString("valeur_lue")),
                        Optional.ofNullable(colonnes.getString("motif")).map(MotifEcart::valueOf)))
                .list();
        return champs.isEmpty() ? Optional.empty() : Optional.of(new ComparaisonIdentite(champs));
    }

    /** Les 6 valeurs retenues d'un dossier VALIDE (#134), dans l'ordre du formulaire. */
    private List<ValeurRetenue> valeursRetenues(UUID id) {
        return jdbc.sql("""
                        SELECT champ, origine, valeur, correction_brute
                        FROM valeur_retenue
                        WHERE dossier_id = :id
                        ORDER BY ordre""")
                .param("id", id)
                .query((colonnes, numeroLigne) -> new ValeurRetenue(Champ.depuisCle(colonnes.getString("champ")),
                        OrigineValeur.valueOf(colonnes.getString("origine")), colonnes.getString("valeur"),
                        Optional.ofNullable(colonnes.getString("correction_brute"))))
                .list();
    }
}
