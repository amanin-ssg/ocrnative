package fr.ocrnative.infrastructure.web;

import fr.ocrnative.application.port.in.DeposerDossier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DepotDossierControleur {

    public DepotDossierControleur(DeposerDossier deposerDossier) {
    }

    public ResponseEntity<?> deposer() {
        throw new UnsupportedOperationException("à implémenter");
    }
}
