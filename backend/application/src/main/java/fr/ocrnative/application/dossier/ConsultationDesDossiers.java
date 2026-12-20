package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.domain.dossier.StatutDossier;

import java.util.List;
import java.util.Optional;

/** Stub rouge (#103). */
public class ConsultationDesDossiers implements ConsulterDossiers {

    public ConsultationDesDossiers(ResumesDossiers resumes) {
    }

    @Override
    public List<ResumeDossier> consulter(Optional<StatutDossier> statut) {
        return List.of();
    }
}
