package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.identite.SaisieIdentite;

import java.util.Objects;

/**
 * Saisie de l'étape 1 et contenu du fichier joint (null si aucun fichier n'est joint).
 * Le nom d'origine du fichier n'est volontairement pas transmis : il n'est jamais utilisé.
 * <p>
 * Le tableau n'est pas copié (un fichier de 10 Mo) : la demande est éphémère, ni conservée ni comparée,
 * et son equals compare donc le tableau par référence.
 */
public record DemandeDepot(SaisieIdentite identite, byte[] fichier) {

    public DemandeDepot {
        Objects.requireNonNull(identite, "identite");
    }
}
