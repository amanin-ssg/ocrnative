package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;

import java.time.LocalDate;
import java.util.Optional;

/** Stub rouge (#103). */
public record ResumeDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                            Optional<Integer> champsEnErreur, Optional<CauseEchecOcr> causeEchec) {
}
