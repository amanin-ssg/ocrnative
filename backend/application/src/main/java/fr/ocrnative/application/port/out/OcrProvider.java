package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;

/**
 * Port sortant vers le fournisseur de lecture automatique (OCR) de la carte.
 *
 * <p><strong>Contrat</strong>, vérifié pour chaque adaptateur par le test de contrat {@code OcrProviderContrat}
 * (à venir avec #75), qui reçoit le délai maximal déclaré par l'adaptateur :
 * <ul>
 *   <li>{@code lire} <strong>ne lève jamais d'exception</strong> pour un problème du fournisseur ou du document :
 *   toute panne devient un {@link LectureOcr.Echouee} avec sa cause ({@code FOURNISSEUR_INDISPONIBLE},
 *   {@code DELAI_DEPASSE}, ou {@code DOCUMENT_NON_RECONNU} pour un document qui n'est pas une CNI nouveau format,
 *   vide ou corrompu) ;</li>
 *   <li>une lecture réussie porte les 6 champs comparés, chacun lu en texte brut, absent ou illisible ;</li>
 *   <li>le texte est rendu tel que lu sur la carte : ni conversion des dates ni normalisation (#9) ;</li>
 *   <li>l'appel est bloquant et rend la main dans un délai borné, propre à chaque adaptateur.</li>
 * </ul>
 */
public interface OcrProvider {

    LectureOcr lire(DocumentALire document);
}
