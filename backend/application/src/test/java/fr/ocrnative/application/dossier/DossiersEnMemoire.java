package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.out.Dossiers;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.SuiviOcr;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Faux du port Dossiers : compteur annuel en mémoire, panne d'enregistrement simulable,
 * réservation et écriture conditionnelle de l'issue d'une lecture comme le décrit le port.
 */
class DossiersEnMemoire implements Dossiers {

    final List<Dossier> enregistres = new ArrayList<>();
    private final Map<Integer, NumeroDossier> derniers = new HashMap<>();
    private final Map<NumeroDossier, ComparaisonIdentite> comparaisons = new HashMap<>();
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

    @Override
    public List<Dossier> reserverPourLecture(Instant maintenant, int lot) {
        List<Dossier> reserves = enregistres.stream()
                .filter(dossier -> dossier.ocr() instanceof SuiviOcr.EnAttente attente
                        && !attente.prochaineTentative().isAfter(maintenant))
                .sorted(Comparator.comparing((Dossier dossier) -> ((SuiviOcr.EnAttente) dossier.ocr()).prochaineTentative())
                        .thenComparing(dossier -> dossier.numero().valeur()))
                .limit(lot)
                .map(dossier -> dossier.commencerLecture(maintenant))
                .toList();
        reserves.forEach(this::remplacer);
        return reserves;
    }

    @Override
    public List<Dossier> lecturesCommenceesAvant(Instant limite) {
        return enregistres.stream()
                .filter(dossier -> dossier.ocr() instanceof SuiviOcr.EnCours enCours && enCours.debut().isBefore(limite))
                .toList();
    }

    @Override
    public boolean enregistrerIssueDeLecture(Dossier issue, Optional<ComparaisonIdentite> comparaison) {
        if ((issue.ocr() instanceof SuiviOcr.Terminee) != comparaison.isPresent()) {
            throw new IllegalArgumentException("Comparaison présente si et seulement si le dossier est OCR_TERMINE");
        }
        Optional<Dossier> enBase = parNumero(issue.numero());
        if (enBase.isEmpty() || !(enBase.get().ocr() instanceof SuiviOcr.EnCours enCours)
                || enCours.essais() != issue.ocr().essais()) {
            return false;
        }
        remplacer(issue);
        comparaison.ifPresent(compare -> comparaisons.put(issue.numero(), compare));
        return true;
    }

    @Override
    public List<Dossier> terminesSansComparaison(int lot) {
        return enregistres.stream()
                .filter(dossier -> dossier.ocr() instanceof SuiviOcr.Terminee && !comparaisons.containsKey(dossier.numero()))
                .sorted(Comparator.comparing(dossier -> dossier.numero().valeur()))
                .limit(lot)
                .toList();
    }

    @Override
    public boolean enregistrerComparaison(Dossier dossier, ComparaisonIdentite comparaison) {
        Optional<Dossier> enBase = parNumero(dossier.numero());
        if (enBase.isEmpty() || !(enBase.get().ocr() instanceof SuiviOcr.Terminee)
                || comparaisons.containsKey(dossier.numero())) {
            return false;
        }
        comparaisons.put(dossier.numero(), comparaison);
        return true;
    }

    @Override
    public Optional<ComparaisonIdentite> comparaisonDe(NumeroDossier numero) {
        return Optional.ofNullable(comparaisons.get(numero));
    }

    private void remplacer(Dossier dossier) {
        enregistres.replaceAll(existant -> existant.numero().equals(dossier.numero()) ? dossier : existant);
    }
}
