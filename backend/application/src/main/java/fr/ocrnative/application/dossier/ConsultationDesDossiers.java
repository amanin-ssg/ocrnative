package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.application.port.out.ResumesDossiers;
import fr.ocrnative.domain.dossier.StatutDossier;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cas d'usage {@link ConsulterDossiers} (#103) : lecture seule, le filtre et le tri sont confiés au port de lecture,
 * qui les fait en une requête.
 */
public class ConsultationDesDossiers implements ConsulterDossiers {

    private final ResumesDossiers resumes;

    public ConsultationDesDossiers(ResumesDossiers resumes) {
        this.resumes = Objects.requireNonNull(resumes, "resumes");
    }

    @Override
    public List<ResumeDossier> consulter(Optional<StatutDossier> statut) {
        Objects.requireNonNull(statut, "statut");
        return resumes.lister(statut);
    }
}
