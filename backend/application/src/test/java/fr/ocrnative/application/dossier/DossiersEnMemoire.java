package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Faux du port Dossiers : compteur annuel en mémoire, panne d'enregistrement simulable. */
class DossiersEnMemoire implements Dossiers {

    final List<Dossier> enregistres = new ArrayList<>();
    private final Map<Integer, NumeroDossier> derniers = new HashMap<>();
    int numerosReserves;
    RuntimeException panneAEnregistrement;

    void dernierNumero(NumeroDossier numero) {
        derniers.put(numero.annee(), numero);
    }

    @Override
    public NumeroDossier prochainNumero(int annee) {
        numerosReserves++;
        NumeroDossier prochain = derniers.containsKey(annee) ? derniers.get(annee).suivant() : NumeroDossier.premier(annee);
        derniers.put(annee, prochain);
        return prochain;
    }

    @Override
    public void enregistrer(Dossier dossier) {
        if (panneAEnregistrement != null) {
            throw panneAEnregistrement;
        }
        enregistres.add(dossier);
    }

    @Override
    public Optional<Dossier> parNumero(NumeroDossier numero) {
        return enregistres.stream().filter(dossier -> dossier.numero().equals(numero)).findFirst();
    }
}
