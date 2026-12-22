package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.comparaison.MotifEcart;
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
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.domain.saisie.Champ;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Adaptateur JDBC du port {@link Dossiers} (pas de JPA).
 */
@Repository
public class DossiersJdbc implements Dossiers {

    /** Dossier et, s'il a été lu, ses valeurs lues. */
    private static final String SELECTION = "SELECT * FROM dossier d LEFT JOIN lecture_ocr l ON l.dossier_id = d.id";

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
                            piece_type, piece_taille, piece_nombre_de_pages, piece_empreinte_sha256, piece_reference,
                            essais_ocr, prochaine_tentative_ocr, debut_ocr, fin_ocr, cause_echec_ocr)
                        VALUES (
                            :id, :annee, :sequence, :statut, :soumisLe,
                            :nomDeNaissanceBrut, :nomDeNaissance, :nomDUsageBrut, :nomDUsage,
                            :prenomsBrut, :prenoms,
                            :naissanceJour, :naissanceMois, :naissanceAnnee, :dateDeNaissance,
                            :lieuBrut, :lieu, :numeroDocumentBrut, :numeroDocument,
                            :expirationJour, :expirationMois, :expirationAnnee, :dateExpiration,
                            :pieceType, :pieceTaille, :piecePages, :pieceEmpreinte, :pieceReference,
                            :essais, :prochaineTentative, :debut, :fin, :cause)""")
                .params(colonnesDuSuivi(dossier))
                .param("annee", dossier.numero().annee())
                .param("sequence", dossier.numero().sequence())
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
        return jdbc.sql(SELECTION + " WHERE d.annee = :annee AND d.sequence = :sequence")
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
        return new Dossier(
                new IdentifiantDossier(ligne.getObject("id", UUID.class)),
                new NumeroDossier(ligne.getInt("annee"), ligne.getInt("sequence")),
                ligne.getObject("soumis_le", LocalDate.class),
                identite,
                piece,
                suivi(ligne));
    }

    private static SuiviOcr suivi(ResultSet ligne) throws SQLException {
        int essais = ligne.getInt("essais_ocr");
        NumeroDossier numero = new NumeroDossier(ligne.getInt("annee"), ligne.getInt("sequence"));
        return switch (StatutDossier.valueOf(ligne.getString("statut"))) {
            case SOUMIS -> new SuiviOcr.EnAttente(essais, instant(ligne, "prochaine_tentative_ocr"));
            case OCR_EN_COURS -> new SuiviOcr.EnCours(essais, instant(ligne, "debut_ocr"));
            case OCR_TERMINE -> new SuiviOcr.Terminee(essais, instant(ligne, "debut_ocr"), instant(ligne, "fin_ocr"),
                    champsLus(ligne, numero));
            case OCR_ECHEC -> new SuiviOcr.EnEchec(essais, instant(ligne, "debut_ocr"), instant(ligne, "fin_ocr"),
                    CauseEchecOcr.valueOf(ligne.getString("cause_echec_ocr")));
            // un dossier validé (#12) n'est plus dans le cycle de lecture : il est lu par DetailsDossiersJdbc
            case VALIDE -> throw new IllegalStateException("Dossier validé, hors du cycle de lecture : " + numero);
        };
    }

    private static ChampsLus champsLus(ResultSet ligne, NumeroDossier numero) throws SQLException {
        if (ligne.getObject("dossier_id") == null) {
            throw new IllegalStateException("Dossier " + numero.valeur() + " OCR_TERMINE sans valeurs lues (table lecture_ocr)");
        }
        return new ChampsLus(valeurLue(ligne, "nom_de_naissance"), valeurLue(ligne, "prenoms"),
                valeurLue(ligne, "date_de_naissance"), valeurLue(ligne, "lieu_de_naissance"),
                valeurLue(ligne, "numero_document"), valeurLue(ligne, "date_expiration"));
    }

    /** Les colonnes de lecture_ocr portent le suffixe _etat ou _texte : pas de collision avec celles du dossier. */
    private static ValeurLue valeurLue(ResultSet ligne, String champ) throws SQLException {
        String etat = ligne.getString(champ + "_etat");
        return switch (etat) {
            case "LUE" -> ValeurLue.lue(ligne.getString(champ + "_texte"));
            case "ABSENTE" -> ValeurLue.absente();
            case "ILLISIBLE" -> ValeurLue.illisible();
            default -> throw new IllegalStateException("État de valeur lue inconnu pour " + champ + " : " + etat);
        };
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, OffsetDateTime.class).toInstant();
    }

    /** Identifiant, statut et colonnes du suivi de lecture ; une colonne que l'état ne porte pas vaut null. */
    private static Map<String, Object> colonnesDuSuivi(Dossier dossier) {
        Map<String, Object> colonnes = new HashMap<>();
        colonnes.put("id", dossier.id().valeur());
        colonnes.put("statut", dossier.statut().name());
        colonnes.put("essais", dossier.ocr().essais());
        colonnes.put("prochaineTentative", horodatage(null));
        colonnes.put("debut", horodatage(null));
        colonnes.put("fin", horodatage(null));
        colonnes.put("cause", texte(null));
        switch (dossier.ocr()) {
            case SuiviOcr.EnAttente attente -> colonnes.put("prochaineTentative", horodatage(attente.prochaineTentative()));
            case SuiviOcr.EnCours enCours -> colonnes.put("debut", horodatage(enCours.debut()));
            case SuiviOcr.Terminee terminee -> {
                colonnes.put("debut", horodatage(terminee.debut()));
                colonnes.put("fin", horodatage(terminee.fin()));
            }
            case SuiviOcr.EnEchec echec -> {
                colonnes.put("debut", horodatage(echec.debut()));
                colonnes.put("fin", horodatage(echec.fin()));
                colonnes.put("cause", texte(echec.cause().name()));
            }
        }
        return colonnes;
    }

    /** Valeur typée, pour qu'un null soit transmis avec son type SQL. */
    private static SqlParameterValue horodatage(Instant instant) {
        return new SqlParameterValue(Types.TIMESTAMP_WITH_TIMEZONE, instant == null ? null : instant.atOffset(ZoneOffset.UTC));
    }

    private static SqlParameterValue texte(String texte) {
        return new SqlParameterValue(Types.VARCHAR, texte);
    }

    /**
     * Une seule requête courte : les dossiers choisis sont verrouillés en sautant ceux qu'un autre traitement
     * a déjà verrouillés ({@code SKIP LOCKED}), puis passés à OCR_EN_COURS comme le fait
     * {@link Dossier#commencerLecture(Instant)}. Aucun verrou n'est gardé pendant la lecture.
     */
    @Override
    public List<Dossier> reserverPourLecture(Instant maintenant, int lot) {
        if (lot < 1) {
            throw new IllegalArgumentException("Un lot compte au moins un dossier : " + lot);
        }
        return jdbc.sql("""
                        WITH choisis AS (
                            SELECT id, prochaine_tentative_ocr AS prete_depuis FROM dossier
                            WHERE statut = 'SOUMIS' AND prochaine_tentative_ocr <= :maintenant
                            ORDER BY prochaine_tentative_ocr, annee, sequence
                            LIMIT :lot
                            FOR UPDATE SKIP LOCKED),
                        reserves AS (
                            UPDATE dossier d
                            SET statut = 'OCR_EN_COURS', essais_ocr = d.essais_ocr + 1, debut_ocr = :maintenant,
                                prochaine_tentative_ocr = NULL
                            FROM choisis
                            WHERE d.id = choisis.id
                            RETURNING d.*, choisis.prete_depuis)
                        SELECT * FROM reserves ORDER BY prete_depuis, annee, sequence""")
                .param("maintenant", horodatage(maintenant))
                .param("lot", lot)
                .query(DossiersJdbc::dossier)
                .list();
    }

    @Override
    public List<Dossier> lecturesCommenceesAvant(Instant limite) {
        return jdbc.sql(SELECTION + """
                         WHERE d.statut = 'OCR_EN_COURS' AND d.debut_ocr < :limite
                        ORDER BY d.debut_ocr, d.annee, d.sequence""")
                .param("limite", horodatage(limite))
                .query(DossiersJdbc::dossier)
                .list();
    }

    /**
     * Mise à jour conditionnée au statut OCR_EN_COURS et au nombre d'essais : une issue tardive ne change rien.
     * Les valeurs d'une lecture réussie et sa comparaison (#94) sont insérées par la même requête, donc avec le
     * statut, atomiquement : si l'une des écritures échoue, le dossier reste OCR_EN_COURS et sera relu.
     */
    @Override
    public boolean enregistrerIssueDeLecture(Dossier dossier, Optional<ComparaisonIdentite> comparaison) {
        if ((dossier.ocr() instanceof SuiviOcr.Terminee) != comparaison.isPresent()) {
            throw new IllegalArgumentException("Dossier " + dossier.numero().valeur() + " " + dossier.statut()
                    + " : la comparaison accompagne un dossier OCR_TERMINE, et lui seul");
        }
        String miseAJour = """
                UPDATE dossier
                SET statut = :statut, prochaine_tentative_ocr = :prochaineTentative, debut_ocr = :debut,
                    fin_ocr = :fin, cause_echec_ocr = :cause
                WHERE id = :id AND statut = 'OCR_EN_COURS' AND essais_ocr = :essais""";
        if (!(dossier.ocr() instanceof SuiviOcr.Terminee terminee)) {
            return jdbc.sql(miseAJour).params(colonnesDuSuivi(dossier)).update() == 1;
        }
        Map<String, Object> colonnes = colonnesDuSuivi(dossier);
        ChampsLus champs = terminee.champs();
        ajouter(colonnes, "nomDeNaissance", champs.nomDeNaissance());
        ajouter(colonnes, "prenoms", champs.prenoms());
        ajouter(colonnes, "dateDeNaissance", champs.dateDeNaissance());
        ajouter(colonnes, "lieuDeNaissance", champs.lieuDeNaissance());
        ajouter(colonnes, "numeroDocument", champs.numeroDocument());
        ajouter(colonnes, "dateExpiration", champs.dateExpiration());
        colonnes.putAll(colonnesDeLaComparaison(comparaison.get()));
        return jdbc.sql("WITH termine AS (" + miseAJour + """
                         RETURNING id),
                        lue AS (
                            INSERT INTO lecture_ocr (dossier_id,
                                nom_de_naissance_etat, nom_de_naissance_texte, prenoms_etat, prenoms_texte,
                                date_de_naissance_etat, date_de_naissance_texte, lieu_de_naissance_etat, lieu_de_naissance_texte,
                                numero_document_etat, numero_document_texte, date_expiration_etat, date_expiration_texte)
                            SELECT id,
                                :nomDeNaissanceEtat, :nomDeNaissanceTexte, :prenomsEtat, :prenomsTexte,
                                :dateDeNaissanceEtat, :dateDeNaissanceTexte, :lieuDeNaissanceEtat, :lieuDeNaissanceTexte,
                                :numeroDocumentEtat, :numeroDocumentTexte, :dateExpirationEtat, :dateExpirationTexte
                            FROM termine
                            RETURNING dossier_id)
                        """ + INSERTION_COMPARAISON + " FROM lue CROSS JOIN " + VALEURS_COMPARAISON)
                .params(colonnes)
                .update() == ComparaisonIdentite.CHAMPS_COMPARES.size();
    }

    /** Colonnes de comparaison_champ, remplies depuis une source qui expose dossier_id. */
    private static final String INSERTION_COMPARAISON = """
            INSERT INTO comparaison_champ (dossier_id, champ, ordre, valeur_saisie, valeur_lue, verdict, motif)
            SELECT dossier_id, v.champ, v.ordre, v.valeur_saisie, v.valeur_lue, v.verdict, v.motif""";

    /** Les 6 lignes d'une comparaison, en paramètres nommés (voir {@link #colonnesDeLaComparaison}). */
    private static final String VALEURS_COMPARAISON = "(VALUES "
            + IntStream.rangeClosed(1, ComparaisonIdentite.CHAMPS_COMPARES.size())
            .mapToObj(ordre -> "(:champ%1$d, %1$d, :saisie%1$d, :lue%1$d, :verdict%1$d, :motif%1$d)".formatted(ordre))
            .collect(Collectors.joining(", "))
            + ") AS v (champ, ordre, valeur_saisie, valeur_lue, verdict, motif)";

    private static Map<String, Object> colonnesDeLaComparaison(ComparaisonIdentite comparaison) {
        Map<String, Object> colonnes = new HashMap<>();
        for (int i = 0; i < comparaison.champs().size(); i++) {
            ComparaisonChamp champ = comparaison.champs().get(i);
            int ordre = i + 1;
            colonnes.put("champ" + ordre, texte(champ.champ().cle()));
            colonnes.put("saisie" + ordre, texte(champ.saisie()));
            colonnes.put("lue" + ordre, texte(champ.lue().orElse(null)));
            colonnes.put("verdict" + ordre, texte(champ.verdict().name()));
            colonnes.put("motif" + ordre, texte(champ.motif().map(Enum::name).orElse(null)));
        }
        return colonnes;
    }

    @Override
    public List<Dossier> terminesSansComparaison(int lot) {
        if (lot < 1) {
            throw new IllegalArgumentException("Un lot compte au moins un dossier : " + lot);
        }
        return jdbc.sql(SELECTION + """
                         WHERE d.statut = 'OCR_TERMINE'
                          AND NOT EXISTS (SELECT 1 FROM comparaison_champ c WHERE c.dossier_id = d.id)
                        ORDER BY d.annee, d.sequence
                        LIMIT :lot""")
                .param("lot", lot)
                .query(DossiersJdbc::dossier)
                .list();
    }

    /**
     * Insertion conditionnée au statut OCR_TERMINE ; un rattrapage concurrent attend la fin du premier sur la clé
     * (dossier, champ), puis n'écrit rien.
     */
    @Override
    public boolean enregistrerComparaison(Dossier dossier, ComparaisonIdentite comparaison) {
        Map<String, Object> colonnes = colonnesDeLaComparaison(comparaison);
        colonnes.put("id", dossier.id().valeur());
        return jdbc.sql("WITH termine AS (SELECT id AS dossier_id FROM dossier WHERE id = :id AND statut = 'OCR_TERMINE') "
                        + INSERTION_COMPARAISON + " FROM termine CROSS JOIN " + VALEURS_COMPARAISON
                        + " ON CONFLICT DO NOTHING")
                .params(colonnes)
                .update() > 0;
    }

    @Override
    public Optional<ComparaisonIdentite> comparaisonDe(NumeroDossier numero) {
        List<ComparaisonChamp> champs = jdbc.sql("""
                        SELECT c.champ, c.valeur_saisie, c.valeur_lue, c.motif
                        FROM comparaison_champ c JOIN dossier d ON d.id = c.dossier_id
                        WHERE d.annee = :annee AND d.sequence = :sequence
                        ORDER BY c.ordre""")
                .param("annee", numero.annee())
                .param("sequence", numero.sequence())
                .query((ligne, numeroLigne) -> new ComparaisonChamp(Champ.depuisCle(ligne.getString("champ")),
                        ligne.getString("valeur_saisie"), Optional.ofNullable(ligne.getString("valeur_lue")),
                        Optional.ofNullable(ligne.getString("motif")).map(MotifEcart::valueOf)))
                .list();
        return champs.isEmpty() ? Optional.empty() : Optional.of(new ComparaisonIdentite(champs));
    }

    private static void ajouter(Map<String, Object> colonnes, String champ, ValeurLue valeur) {
        String etat = switch (valeur) {
            case ValeurLue.Lue lue -> "LUE";
            case ValeurLue.Absente absente -> "ABSENTE";
            case ValeurLue.Illisible illisible -> "ILLISIBLE";
        };
        colonnes.put(champ + "Etat", etat);
        colonnes.put(champ + "Texte", texte(valeur instanceof ValeurLue.Lue lue ? lue.texte() : null));
    }

    private static SaisieDate date(ResultSet ligne, String colonne) throws SQLException {
        return new SaisieDate(ligne.getString(colonne + "_jour_brut"), ligne.getString(colonne + "_mois_brut"),
                ligne.getString(colonne + "_annee_brut"));
    }
}
