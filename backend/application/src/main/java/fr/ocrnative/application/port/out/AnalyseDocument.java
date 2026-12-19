package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.AnalyseContenu;

/**
 * Port d'analyse du contenu d'un fichier : signature d'abord, puis lisibilité et nombre de pages
 * (contrat détaillé dans {@link AnalyseContenu}, utilisé par les règles du domaine).
 */
public interface AnalyseDocument extends AnalyseContenu {
}
