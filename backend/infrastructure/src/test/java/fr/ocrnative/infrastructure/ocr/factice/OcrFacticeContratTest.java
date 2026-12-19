package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.infrastructure.analyse.AnalysePdfBox;
import fr.ocrnative.infrastructure.ocr.OcrProviderContrat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Duration;

import static fr.ocrnative.domain.ocr.ValeurLue.lue;
import static fr.ocrnative.infrastructure.ocr.factice.OcrFacticeTest.CARTES;

/** Le faux fournisseur respecte le contrat du port, avec les images de démo. */
class OcrFacticeContratTest extends OcrProviderContrat {

    private static final Duration DELAI = Duration.ofMillis(100);

    private static final OcrProvider ADAPTATEUR =
            new OcrFactice(FixturesOcrFactice.charger("ocr-factice"), CasFactice.CONFORME, DELAI, new AnalysePdfBox());

    @Override
    protected OcrProvider adaptateur() {
        return ADAPTATEUR;
    }

    @Override
    protected DocumentALire documentLisible() {
        return image("carte-conforme.png");
    }

    @Override
    protected LectureOcr.Reussie lectureAttendue() {
        return new LectureOcr.Reussie(new ChampsLus(lue("DUPONT"), lue("HELENE, LOUISE"), lue("14 07 1990"),
                lue("LYON (69)"), lue("AB12CD345"), lue("03 05 2033")));
    }

    @Override
    protected DocumentALire documentQuiNEstPasUneCni() {
        return image("carte-echec.png");
    }

    @Override
    protected Duration delaiMaximal() {
        return DELAI.plusSeconds(2);
    }

    private static DocumentALire image(String nom) {
        try {
            return document(TypeDocument.PNG, Files.readAllBytes(CARTES.resolve(nom)));
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }
}
