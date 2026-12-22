package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.dossier.NumeroDossier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Objects;
import java.util.Optional;

/** Adaptateur JDBC du port {@link ValidationsDossiers} (#134). */
@Repository
public class ValidationsDossiersJdbc implements ValidationsDossiers {

    private final JdbcClient jdbc;

    public ValidationsDossiersJdbc(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
    }

    @Override
    public Optional<DossierADecider> aDecider(NumeroDossier numero) {
        throw new UnsupportedOperationException("#134");
    }

    @Override
    public boolean enregistrer(DossierADecider lu, ResultatDecision.Acceptee validation) {
        throw new UnsupportedOperationException("#134");
    }
}
