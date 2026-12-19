package fr.ocrnative.infrastructure.web;

import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.util.List;

/** Corps des réponses 400 et 413 : { "erreurs": [ { "champ", "code" } ] }. */
record CorpsErreurs(List<Erreur> erreurs) {

    record Erreur(String champ, String code) {
    }

    static CorpsErreurs de(List<ErreurDeSaisie> erreurs) {
        return new CorpsErreurs(erreurs.stream()
                .map(erreur -> new Erreur(erreur.champ().cle(), erreur.code().name()))
                .toList());
    }
}
