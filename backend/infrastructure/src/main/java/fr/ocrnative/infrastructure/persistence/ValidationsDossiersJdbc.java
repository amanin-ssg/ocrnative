package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.ZoneOffset;
import java.sql.Types;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Adaptateur JDBC du port {@link ValidationsDossiers} (#134).
 * <p>
 * Lecture : le dossier à juger se déduit de son détail (#114), comparaison figée comprise. Écriture : une seule
 * requête, donc une seule transaction, qui passe le dossier en VALIDE à condition qu'il ait encore le statut lu, puis
 * insère ses 6 valeurs retenues à partir de la ligne mise à jour. Si une autre validation est passée entre-temps, la
 * mise à jour ne trouve aucune ligne (PostgreSQL réévalue la condition après l'attente du verrou) et rien n'est inséré ;
 * si l'insertion échoue, la mise à jour est annulée avec elle.
 */
@Repository
public class ValidationsDossiersJdbc implements ValidationsDossiers {

    private static final Set<StatutDossier> VALIDABLES = Set.of(StatutDossier.OCR_TERMINE, StatutDossier.OCR_ECHEC);

    /** Les 6 valeurs retenues, en paramètres nommés (voir {@link #colonnes}). */
    private static final String VALEURS = "(VALUES "
            + IntStream.rangeClosed(1, ComparaisonIdentite.CHAMPS_COMPARES.size())
            .mapToObj(ordre -> "(:champ%1$d, %1$d, :origine%1$d, :valeur%1$d, :brute%1$d)".formatted(ordre))
            .collect(Collectors.joining(", "))
            + ") AS v (champ, ordre, origine, valeur, correction_brute)";

    private final JdbcClient jdbc;
    private final DetailsDossiersJdbc details;

    public ValidationsDossiersJdbc(JdbcClient jdbc, DetailsDossiersJdbc details) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.details = Objects.requireNonNull(details, "details");
    }

    @Override
    public Optional<DossierADecider> aDecider(NumeroDossier numero) {
        Objects.requireNonNull(numero, "numero");
        return details.detail(numero).map(ValidationsDossiersJdbc::aDecider);
    }

    private static DossierADecider aDecider(DetailDossier detail) {
        return new DossierADecider(detail.numero(), detail.statut(), detail.deposeLe(),
                detail.saisies().stream().collect(Collectors.toMap(DetailDossier.ChampSaisi::champ,
                        DetailDossier.ChampSaisi::valeur)),
                detail.comparaison());
    }

    @Override
    public boolean enregistrer(DossierADecider lu, ResultatDecision.Acceptee validation) {
        Objects.requireNonNull(lu, "lu");
        Objects.requireNonNull(validation, "validation");
        if (!lu.numero().equals(validation.numero())) {
            throw new IllegalArgumentException("La validation porte sur " + validation.numero() + ", pas sur "
                    + lu.numero());
        }
        if (!VALIDABLES.contains(lu.statut())) {
            return false;
        }
        int lignes = jdbc.sql("""
                        WITH valide AS (
                            UPDATE dossier SET statut = 'VALIDE', valide_le = :valideLe
                            WHERE annee = :annee AND sequence = :sequence AND statut = :statutLu
                            RETURNING id)
                        INSERT INTO valeur_retenue (dossier_id, champ, ordre, origine, valeur, correction_brute)
                        SELECT valide.id, v.champ, v.ordre, v.origine, v.valeur, v.correction_brute
                        FROM valide CROSS JOIN\s""" + VALEURS)
                .params(colonnes(lu, validation))
                .update();
        return lignes == ComparaisonIdentite.CHAMPS_COMPARES.size();
    }

    private static Map<String, Object> colonnes(DossierADecider lu, ResultatDecision.Acceptee validation) {
        Map<String, Object> colonnes = new HashMap<>();
        colonnes.put("valideLe", new SqlParameterValue(Types.TIMESTAMP_WITH_TIMEZONE,
                validation.valideLe().atOffset(ZoneOffset.UTC)));
        colonnes.put("annee", lu.numero().annee());
        colonnes.put("sequence", lu.numero().sequence());
        colonnes.put("statutLu", texte(lu.statut().name()));
        List<ValeurRetenue> valeurs = validation.valeurs();
        for (int i = 0; i < valeurs.size(); i++) {
            ValeurRetenue valeur = valeurs.get(i);
            int ordre = i + 1;
            colonnes.put("champ" + ordre, texte(valeur.champ().cle()));
            colonnes.put("origine" + ordre, texte(valeur.origine().name()));
            colonnes.put("valeur" + ordre, texte(valeur.valeur()));
            colonnes.put("brute" + ordre, texte(valeur.correctionBrute().orElse(null)));
        }
        return colonnes;
    }

    private static SqlParameterValue texte(String texte) {
        return new SqlParameterValue(Types.VARCHAR, texte);
    }
}
