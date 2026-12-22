package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDocument;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/** Adaptateur web de l'image du document (US-11.3, #116). */
@RestController
public class DocumentDossierControleur {

    private final ConsulterDocument consulterDocument;

    public DocumentDossierControleur(ConsulterDocument consulterDocument) {
        this.consulterDocument = Objects.requireNonNull(consulterDocument, "consulterDocument");
    }

    @GetMapping("/api/agent/dossiers/{numero}/document")
    public ResponseEntity<Object> document(@PathVariable String numero) {
        return ResponseEntity.status(501).build();
    }
}
