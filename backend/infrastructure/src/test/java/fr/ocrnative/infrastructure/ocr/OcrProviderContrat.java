package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Duration;

/**
 * Contrat du port {@link OcrProvider}, rejoué sur chaque adaptateur : le faux fournisseur ({@code OcrFacticeContratTest})
 * et l'adaptateur de la vraie IA (#13). Une sous-classe fournit l'adaptateur et son jeu de cas ; les règles
 * s'exécutent sans rien réécrire.
 */
public abstract class OcrProviderContrat {

    /** L'adaptateur à vérifier. */
    protected abstract OcrProvider adaptateur();

    /** Un document que l'adaptateur sait lire. */
    protected abstract DocumentALire documentLisible();

    /** La lecture attendue pour {@link #documentLisible()}. */
    protected abstract LectureOcr.Reussie lectureAttendue();

    /** Un document bien formé qui n'est pas une CNI nouveau format (une facture, par exemple). */
    protected abstract DocumentALire documentQuiNEstPasUneCni();

    /** Délai maximal déclaré par l'adaptateur pour une lecture. */
    protected abstract Duration delaiMaximal();

    protected static DocumentALire document(TypeDocument type, byte[] contenu) {
        return new DocumentALire(type, contenu);
    }
}
