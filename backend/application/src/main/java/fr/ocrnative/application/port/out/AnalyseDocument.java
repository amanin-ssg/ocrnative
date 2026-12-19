package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.AnalyseFichier;

/**
 * Port d'analyse du contenu d'un fichier : type réel par signature, lisibilité, nombre de pages.
 */
public interface AnalyseDocument {

    AnalyseFichier analyser(byte[] contenu);
}
