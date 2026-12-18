import { Accordion } from "@codegouvfr/react-dsfr/Accordion";
import { useId } from "react";

const TITRE = "Où trouver ces informations ?";

/** Schéma indicatif du recto de la CNI, numéroté comme la liste qui le double. */
function SchemaCarte() {
  const reperes = [
    { n: 5, x: 250, y: 20 },
    { n: 1, x: 206, y: 48 },
    { n: 2, x: 246, y: 68 },
    { n: 3, x: 276, y: 88 },
    { n: 4, x: 206, y: 108 },
    { n: 6, x: 118, y: 154 },
  ];
  // Couleurs DSFR en variables : le schéma suit le thème clair ou sombre.
  return (
    <svg
      data-schema-carte
      aria-hidden="true"
      focusable="false"
      viewBox="0 0 292 184"
      className="fr-mb-2w"
      style={{ display: "block", width: "100%", maxWidth: "18.25rem" }}
    >
      <rect
        x="1"
        y="1"
        width="290"
        height="182"
        rx="12"
        fill="var(--background-alt-blue-france)"
        stroke="var(--border-plain-grey)"
        strokeWidth="2"
      />
      <rect x="16" y="40" width="72" height="92" rx="4" fill="var(--background-contrast-grey)" />
      <g fill="var(--border-default-grey)">
        <rect x="104" y="16" width="120" height="10" rx="2" />
        <rect x="104" y="44" width="90" height="8" rx="2" />
        <rect x="104" y="64" width="130" height="8" rx="2" />
        <rect x="104" y="84" width="70" height="8" rx="2" />
        <rect x="184" y="84" width="80" height="8" rx="2" />
        <rect x="104" y="104" width="90" height="8" rx="2" />
        <rect x="16" y="150" width="90" height="8" rx="2" />
      </g>
      <g fontSize="12" fontWeight="700">
        {reperes.map(({ n, x, y }) => (
          <g key={n}>
            <circle cx={x} cy={y} r="10" fill="var(--background-action-high-blue-france)" />
            <text
              x={x}
              y={y}
              textAnchor="middle"
              dominantBaseline="central"
              fill="var(--text-inverted-blue-france)"
            >
              {n}
            </text>
          </g>
        ))}
      </g>
    </svg>
  );
}

function ContenuAide() {
  return (
    <>
      <SchemaCarte />
      <ol className="fr-text--sm fr-mb-1w">
        <li>Nom de naissance, et nom d'usage s'il y en a un</li>
        <li>Prénoms, séparés par des virgules</li>
        <li>Date de naissance</li>
        <li>Lieu de naissance</li>
        <li>Numéro du document, en haut à droite</li>
        <li>Date d'expiration</li>
      </ol>
      <p className="fr-text--xs fr-mb-0">Schéma simplifié du recto de la carte.</p>
    </>
  );
}

/**
 * Aide « Où trouver ces informations ? » : encadré à côté du formulaire, ou accordéon replié
 * avant le formulaire sur petit écran. Le schéma est décoratif, la liste en est l'équivalent
 * textuel.
 */
export function AideCarte({ repliee }: { repliee: boolean }) {
  const titreId = useId();

  if (repliee) {
    return (
      <Accordion label={TITRE} titleAs="h2" className="fr-mb-3w">
        <ContenuAide />
      </Accordion>
    );
  }
  return (
    <aside aria-labelledby={titreId} className="fr-background-alt--blue-france fr-p-3w">
      <h2 id={titreId} className="fr-h6">
        {TITRE}
      </h2>
      <ContenuAide />
    </aside>
  );
}
