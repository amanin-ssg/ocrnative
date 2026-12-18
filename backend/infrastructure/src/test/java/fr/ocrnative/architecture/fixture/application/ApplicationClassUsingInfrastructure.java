package fr.ocrnative.architecture.fixture.application;

import fr.ocrnative.architecture.fixture.infrastructure.InfrastructureAdapter;

/** Classe volontairement fautive : l'application ne doit pas dépendre de l'infrastructure. */
public class ApplicationClassUsingInfrastructure {

    private final InfrastructureAdapter adapter = new InfrastructureAdapter();

    public String call() {
        return adapter.call();
    }
}
