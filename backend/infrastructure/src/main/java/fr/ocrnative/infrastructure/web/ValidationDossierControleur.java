package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ValiderDossier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/** Adaptateur web de la validation par l'agent (US-12.3, #135). */
@RestController
@RequestMapping("/api/agent/dossiers/{numero}/validation")
public class ValidationDossierControleur {

    private final ValiderDossier validerDossier;

    public ValidationDossierControleur(ValiderDossier validerDossier) {
        this.validerDossier = Objects.requireNonNull(validerDossier, "validerDossier");
    }

    @PostMapping
    public ResponseEntity<Object> valider(@PathVariable String numero, @RequestBody(required = false) String corps) {
        throw new UnsupportedOperationException("#135");
    }
}
