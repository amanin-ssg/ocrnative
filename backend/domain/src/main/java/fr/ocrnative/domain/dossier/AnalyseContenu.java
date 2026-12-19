package fr.ocrnative.domain.dossier;

import java.util.Optional;

/**
 * Analyse du contenu d'un fichier, en deux temps pour ne jamais analyser en entier un fichier refusé :
 * la signature d'abord (quelques octets), puis, seulement si le type et la taille sont acceptés,
 * la lisibilité et le nombre de pages. L'implémentation (PDFBox, décodage d'image) reste dans l'infrastructure.
 */
public interface AnalyseContenu {

    /** Type réel d'après la signature du fichier, vide s'il n'est ni JPEG, ni PNG, ni PDF. */
    Optional<TypeDocument> detecterType(byte[] contenu);

    /** Lisibilité et nombre de pages d'un fichier dont le type et la taille sont acceptés. */
    AnalyseFichier analyser(byte[] contenu, TypeDocument type);
}
