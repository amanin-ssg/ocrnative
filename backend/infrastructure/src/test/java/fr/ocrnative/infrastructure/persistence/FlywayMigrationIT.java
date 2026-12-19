package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.infrastructure.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class FlywayMigrationIT {

    @Autowired
    private Flyway flyway;

    @Test
    void applies_all_migrations_on_postgresql() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied)
                .extracting(migration -> migration.getVersion().getVersion())
                .contains("1", "2");
        assertThat(applied)
                .extracting(MigrationInfo::getState)
                .containsOnly(MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }
}
