package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Adaptateur JDBC du port {@link ResumesDossiers} (#103) : une seule requête, qui ne lit aucune colonne d'identité.
 * Le nombre de champs en erreur est compté dans comparaison_champ (#94) ; sans comparaison, il reste inconnu.
 */
@Repository
public class ResumesDossiersJdbc implements ResumesDossiers {

    private final JdbcClient jdbc;

    public ResumesDossiersJdbc(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
    }

    @Override
    public List<ResumeDossier> lister(Optional<StatutDossier> statut) {
        Objects.requireNonNull(statut, "statut");
        return jdbc.sql("""
                        SELECT d.annee, d.sequence, d.soumis_le, d.statut, d.cause_echec_ocr, c.champs_en_erreur
                        FROM dossier d
                        LEFT JOIN (
                            SELECT dossier_id, count(*) FILTER (WHERE verdict = 'EN_ERREUR') AS champs_en_erreur
                            FROM comparaison_champ
                            GROUP BY dossier_id) c ON c.dossier_id = d.id
                        WHERE CAST(:statut AS VARCHAR) IS NULL OR d.statut = :statut
                        ORDER BY d.annee DESC, d.sequence DESC""")
                .param("statut", new SqlParameterValue(Types.VARCHAR, statut.map(Enum::name).orElse(null)))
                .query(ResumesDossiersJdbc::resume)
                .list();
    }

    private static ResumeDossier resume(ResultSet ligne, int numeroLigne) throws SQLException {
        StatutDossier statut = StatutDossier.valueOf(ligne.getString("statut"));
        // un dossier validé après sa lecture garde son nombre d'écarts d'origine ; après son échec, il n'en a pas
        Optional<Integer> champsEnErreur = statut == StatutDossier.OCR_TERMINE || statut == StatutDossier.VALIDE
                ? Optional.ofNullable(ligne.getObject("champs_en_erreur", Long.class)).map(Math::toIntExact)
                : Optional.empty();
        return new ResumeDossier(new NumeroDossier(ligne.getInt("annee"), ligne.getInt("sequence")),
                ligne.getObject("soumis_le", LocalDate.class), statut, champsEnErreur,
                Optional.ofNullable(ligne.getString("cause_echec_ocr")).map(CauseEchecOcr::valueOf));
    }
}
