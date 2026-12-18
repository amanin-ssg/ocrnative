package fr.ocrnative.architecture.fixture.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Classe volontairement fautive : le domaine ne doit dépendre que du JDK, pas d'une bibliothèque tierce. */
public class DomainClassUsingJackson {

    @JsonProperty("value")
    private String value;

    public String value() {
        return value;
    }
}
