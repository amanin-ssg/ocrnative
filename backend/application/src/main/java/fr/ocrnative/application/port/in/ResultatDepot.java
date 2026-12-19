package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.util.List;
import java.util.Objects;

/**
 * Issue du dépôt : le numéro du dossier créé, ou toutes les erreurs (identité et fichier ensemble).
 */
public sealed interface ResultatDepot {

    record Depose(NumeroDossier numero) implements ResultatDepot {
        public Depose {
            Objects.requireNonNull(numero, "numero");
        }
    }

    record Refuse(List<ErreurDeSaisie> erreurs) implements ResultatDepot {
        public Refuse {
            erreurs = List.copyOf(erreurs);
            if (erreurs.isEmpty()) {
                throw new IllegalArgumentException("Un dépôt refusé a au moins une erreur");
            }
        }
    }
}
