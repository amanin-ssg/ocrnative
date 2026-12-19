package fr.ocrnative.architecture.fixture.infrastructure.web;

import fr.ocrnative.architecture.fixture.application.ApplicationClassUsingInfrastructure;

/** Fautif : un adaptateur web qui appelle un service de l'application au lieu d'un port entrant. */
public class WebAdapterUsingApplicationService {

    private final ApplicationClassUsingInfrastructure service = new ApplicationClassUsingInfrastructure();
}
