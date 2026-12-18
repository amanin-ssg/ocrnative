package fr.ocrnative.architecture.fixture.domain;

import jakarta.annotation.Nullable;

/** Classe volontairement fautive : le domaine ne doit pas dépendre de Jakarta. */
public class DomainClassUsingJakarta {

    @Nullable
    public String value() {
        return null;
    }
}
