package fr.ocrnative.architecture.fixture.domain;

import org.springframework.util.StringUtils;

/** Classe volontairement fautive : le domaine ne doit pas dépendre de Spring. */
public class DomainClassUsingSpring {

    public boolean isBlank(String value) {
        return !StringUtils.hasText(value);
    }
}
