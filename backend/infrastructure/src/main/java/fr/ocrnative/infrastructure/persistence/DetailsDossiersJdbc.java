package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.domain.dossier.NumeroDossier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Objects;
import java.util.Optional;

/** Adaptateur JDBC du port {@link DetailsDossiers} (#114). */
@Repository
public class DetailsDossiersJdbc implements DetailsDossiers {

    private final JdbcClient jdbc;

    public DetailsDossiersJdbc(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
    }

    @Override
    public Optional<DetailDossier> detail(NumeroDossier numero) {
        return Optional.empty();
    }
}
