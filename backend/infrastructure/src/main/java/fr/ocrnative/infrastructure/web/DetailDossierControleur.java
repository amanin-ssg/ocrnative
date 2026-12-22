package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/** Adaptateur web du détail d'un dossier (US-11.2, #115). */
@RestController
@RequestMapping("/api/agent/dossiers/{numero}")
public class DetailDossierControleur {

    private final ConsulterDossier consulterDossier;

    public DetailDossierControleur(ConsulterDossier consulterDossier) {
        this.consulterDossier = Objects.requireNonNull(consulterDossier, "consulterDossier");
    }

    @GetMapping
    public ResponseEntity<Object> detail(@PathVariable String numero) {
        return ResponseEntity.status(501).build();
    }
}
