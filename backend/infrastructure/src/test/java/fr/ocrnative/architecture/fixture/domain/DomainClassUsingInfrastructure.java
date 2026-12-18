package fr.ocrnative.architecture.fixture.domain;

import fr.ocrnative.architecture.fixture.infrastructure.InfrastructureAdapter;

/** Classe volontairement fautive : le domaine ne doit pas dépendre de l'infrastructure. */
public class DomainClassUsingInfrastructure {

    private final InfrastructureAdapter adapter = new InfrastructureAdapter();

    public String call() {
        return adapter.call();
    }
}
