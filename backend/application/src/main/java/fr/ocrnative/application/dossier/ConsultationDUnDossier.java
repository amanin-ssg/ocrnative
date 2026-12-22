package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ConsulterDossier;
import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Objects;
import java.util.Optional;

/** Cas d'usage {@link ConsulterDossier} (#114) : lecture seule, confiée au port de lecture du détail. */
public class ConsultationDUnDossier implements ConsulterDossier {

    private final DetailsDossiers details;

    public ConsultationDUnDossier(DetailsDossiers details) {
        this.details = Objects.requireNonNull(details, "details");
    }

    @Override
    public Optional<DetailDossier> consulter(NumeroDossier numero) {
        Objects.requireNonNull(numero, "numero");
        return details.detail(numero);
    }
}
