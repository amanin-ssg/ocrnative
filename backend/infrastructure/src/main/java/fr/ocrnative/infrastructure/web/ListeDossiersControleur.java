package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.ConsulterDossiers;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Stub rouge (#104). */
@RestController
@RequestMapping("/api/agent/dossiers")
public class ListeDossiersControleur {

    public ListeDossiersControleur(ConsulterDossiers consulterDossiers) {
    }

    @GetMapping
    public ResponseEntity<Object> lister(@RequestParam(name = "statut", required = false) String statut) {
        return ResponseEntity.ok().build();
    }
}
