import type { SubmitEvent } from "react";
import { STATUTS_DOSSIER, type StatutDossier } from "../../shared/dossiers/ConsultationDossiers";
import { LIBELLES_STATUT } from "./libelles";

const TOUS = "";

/**
 * Filtre par statut : appliqué seulement par « Filtrer », jamais au simple choix (RGAA 7.5,
 * pas de changement de contexte). La liste déroulante reflète le filtre de l'adresse.
 */
export function FiltreStatut({
  statut,
  filtrer,
}: {
  statut: StatutDossier | undefined;
  filtrer: (statut: StatutDossier | undefined) => void;
}) {
  const soumettre = (evenement: SubmitEvent<HTMLFormElement>) => {
    evenement.preventDefault();
    const choix = new FormData(evenement.currentTarget).get("statut");
    filtrer(STATUTS_DOSSIER.find((s) => s === choix));
  };

  return (
    <form
      role="search"
      aria-label="Filtrer les dossiers"
      onSubmit={soumettre}
      className="fr-mb-3w"
      style={FORMULAIRE}
    >
      <div className="fr-select-group fr-mb-0" style={{ flex: "0 1 20rem" }}>
        <label className="fr-label" htmlFor="filtre-statut">
          Statut
        </label>
        {/* La clé recrée la liste quand l'adresse change (lien, retour arrière). */}
        <select
          key={statut ?? TOUS}
          className="fr-select"
          id="filtre-statut"
          name="statut"
          defaultValue={statut ?? TOUS}
        >
          <option value={TOUS}>Tous les statuts</option>
          {STATUTS_DOSSIER.map((valeur) => (
            <option key={valeur} value={valeur}>
              {LIBELLES_STATUT[valeur]}
            </option>
          ))}
        </select>
      </div>
      <button type="submit" className="fr-btn">
        Filtrer
      </button>
    </form>
  );
}

const FORMULAIRE = {
  display: "flex",
  flexWrap: "wrap",
  gap: "1rem",
  alignItems: "flex-end",
} as const;
