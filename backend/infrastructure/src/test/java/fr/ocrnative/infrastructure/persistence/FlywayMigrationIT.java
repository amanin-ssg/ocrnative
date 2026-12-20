package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.infrastructure.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class FlywayMigrationIT {

    @Autowired
    private Flyway flyway;

    @Autowired
    private DataSource dataSource;

    @Test
    void applies_all_migrations_on_postgresql() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied)
                .extracting(migration -> migration.getVersion().getVersion())
                .contains("1", "2", "3");
        assertThat(applied)
                .extracting(MigrationInfo::getState)
                .containsOnly(MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }

    /** Migration jouée dans un schéma à part, pour avoir un dossier déposé avant V3. */
    @Test
    void un_dossier_depose_avant_V3_a_0_essai_et_est_pret_a_etre_lu_depuis_le_debut_de_son_jour_de_depot() {
        String schema = "migration_v3";
        Flyway jusquA = Flyway.configure().dataSource(dataSource).schemas(schema).cleanDisabled(false)
                .locations("classpath:db/migration").target("2").load();
        jusquA.clean();
        jusquA.migrate();
        JdbcClient jdbc = JdbcClient.create(dataSource);
        jdbc.sql("INSERT INTO " + schema + """
                .dossier (id, annee, sequence, statut, soumis_le,
                    nom_de_naissance_brut, nom_de_naissance, prenoms_brut, prenoms,
                    date_de_naissance_jour_brut, date_de_naissance_mois_brut, date_de_naissance_annee_brut,
                    date_de_naissance, lieu_de_naissance_brut, lieu_de_naissance, numero_document_brut, numero_document,
                    date_expiration_jour_brut, date_expiration_mois_brut, date_expiration_annee_brut, date_expiration,
                    piece_type, piece_taille, piece_nombre_de_pages, piece_empreinte_sha256, piece_reference)
                VALUES (gen_random_uuid(), 2026, 1, 'SOUMIS', DATE '2026-12-19',
                    'Dupont', 'DUPONT', 'Hélène', 'HELENE', '14', '07', '1990', DATE '1990-07-14',
                    'Lyon (69)', 'LYON (69)', 'AB12CD345', 'AB12CD345', '03', '05', '2033', DATE '2033-05-03',
                    'PNG', 19000, 1, repeat('e', 64), 'reference')""").update();

        Flyway.configure().dataSource(dataSource).schemas(schema).locations("classpath:db/migration").load().migrate();

        Map<String, Object> dossier = jdbc.sql("SELECT statut, essais_ocr, prochaine_tentative_ocr, debut_ocr, fin_ocr, "
                + "cause_echec_ocr FROM " + schema + ".dossier").query().singleRow();
        assertThat(dossier.get("statut")).isEqualTo("SOUMIS");
        assertThat(dossier.get("essais_ocr")).isEqualTo(0);
        assertThat(jdbc.sql("SELECT prochaine_tentative_ocr FROM " + schema + ".dossier").query(OffsetDateTime.class).single())
                .isEqualTo(OffsetDateTime.of(2026, 12, 18, 23, 0, 0, 0, ZoneOffset.UTC));
        assertThat(dossier.get("debut_ocr")).isNull();
        assertThat(dossier.get("fin_ocr")).isNull();
        assertThat(dossier.get("cause_echec_ocr")).isNull();
    }
}
