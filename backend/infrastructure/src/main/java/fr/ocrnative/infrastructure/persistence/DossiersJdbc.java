package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class DossiersJdbc implements Dossiers {

    @Override
    public NumeroDossier prochainNumero(int annee) {
        throw new UnsupportedOperationException("à implémenter");
    }

    @Override
    public void enregistrer(Dossier dossier) {
        throw new UnsupportedOperationException("à implémenter");
    }

    @Override
    public Optional<Dossier> parNumero(NumeroDossier numero) {
        throw new UnsupportedOperationException("à implémenter");
    }
}
