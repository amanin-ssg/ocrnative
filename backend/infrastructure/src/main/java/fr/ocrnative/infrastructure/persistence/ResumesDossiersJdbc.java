package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.domain.dossier.StatutDossier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Stub rouge (#103). */
@Repository
public class ResumesDossiersJdbc implements ResumesDossiers {

    public ResumesDossiersJdbc(JdbcClient jdbc) {
    }

    @Override
    public List<ResumeDossier> lister(Optional<StatutDossier> statut) {
        return List.of();
    }
}
