package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.AnalyseContenu;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Faux fournisseur OCR qui rejoue des lectures préparées, pour démontrer et tester sans IA (#7).
 *
 * <p>Une image de démo ({@code demo/cartes}) est reconnue par son empreinte SHA-256 et donne son cas ; tout autre
 * fichier reçoit le cas par défaut. Un contenu vide, ou qui n'a pas la signature de son type, n'est pas reconnu.
 * Le délai simulé rend l'asynchronisme visible en démo. Conformément au port, aucune exception n'est levée.
 */
public class OcrFactice implements OcrProvider {

    private final FixturesOcrFactice fixtures;
    private final CasFactice casParDefaut;
    private final Duration delai;
    private final AnalyseContenu analyse;

    public OcrFactice(FixturesOcrFactice fixtures, CasFactice casParDefaut, Duration delai, AnalyseContenu analyse) {
        this.fixtures = Objects.requireNonNull(fixtures, "fixtures");
        this.casParDefaut = Objects.requireNonNull(casParDefaut, "casParDefaut");
        this.delai = Objects.requireNonNull(delai, "delai");
        this.analyse = Objects.requireNonNull(analyse, "analyse");
        if (delai.isNegative()) {
            throw new IllegalArgumentException("Le délai simulé ne peut pas être négatif : " + delai);
        }
    }

    @Override
    public LectureOcr lire(DocumentALire document) {
        try {
            Thread.sleep(delai);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            return new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE);
        }
        if (!analyse.detecterType(document.contenu()).equals(Optional.of(document.type()))) {
            return new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);
        }
        CasFactice cas = fixtures.casParEmpreinte()
                .getOrDefault(Empreinte.de(document.contenu()).sha256(), casParDefaut);
        return fixtures.lectures().get(cas);
    }
}
