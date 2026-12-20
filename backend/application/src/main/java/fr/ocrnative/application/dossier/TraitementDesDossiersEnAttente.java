package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.dossier.ReglesDeLecture;

import java.util.List;
import java.util.Objects;

/**
 * Cas d'usage {@link TraiterDossiersEnAttente} (#81).
 */
public class TraitementDesDossiersEnAttente implements TraiterDossiersEnAttente {

    private final Dossiers dossiers;
    private final StockageDocument stockage;
    private final OcrProvider ocr;
    private final Horloge horloge;
    private final ReglesDeLecture regles;
    private final int lot;

    public TraitementDesDossiersEnAttente(Dossiers dossiers, StockageDocument stockage, OcrProvider ocr,
                                          Horloge horloge, ReglesDeLecture regles, int lot) {
        this.dossiers = Objects.requireNonNull(dossiers, "dossiers");
        this.stockage = Objects.requireNonNull(stockage, "stockage");
        this.ocr = Objects.requireNonNull(ocr, "ocr");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
        this.regles = Objects.requireNonNull(regles, "regles");
        this.lot = lot;
    }

    @Override
    public List<TransitionOcr> traiterUnCycle() {
        throw new UnsupportedOperationException("#81");
    }
}
