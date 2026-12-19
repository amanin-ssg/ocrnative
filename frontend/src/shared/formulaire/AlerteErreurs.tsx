import { useEffect, useId, useRef, type MouseEvent } from "react";

/** Une erreur du récapitulatif : le champ à atteindre et le texte du lien. */
export type LienErreur = { cible: string; texte: string };

type AlerteErreursProps = {
  liens: readonly LienErreur[];
  /** Numéro de la soumission : le focus revient sur l'alerte à chacune. */
  soumission: number;
};

/**
 * Récapitulatif d'erreurs DSFR en tête d'un formulaire, qui reçoit le focus (RGAA 7.5, 12.7) :
 * un lien par erreur, dans l'ordre du formulaire. Rôle « alert » nommé par son titre (#55).
 */
export function AlerteErreurs({ liens, soumission }: AlerteErreursProps) {
  const alerte = useRef<HTMLDivElement>(null);
  const titreId = useId();
  useEffect(() => {
    alerte.current?.focus();
  }, [soumission]);

  const total = liens.length;
  const allerAuChamp = (id: string) => (event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault();
    const champ = document.getElementById(id);
    // Centré, pour que l'en-tête ne le masque pas et que son libellé reste visible.
    champ?.scrollIntoView({ block: "center" });
    champ?.focus({ preventScroll: true });
  };

  return (
    <div
      ref={alerte}
      tabIndex={-1}
      role="alert"
      aria-labelledby={titreId}
      className="fr-alert fr-alert--error fr-mb-4w"
    >
      <h2 id={titreId} className="fr-alert__title">
        Le formulaire contient {total} {total > 1 ? "erreurs" : "erreur"}
      </h2>
      <ul>
        {liens.map(({ cible, texte }) => (
          <li key={cible}>
            <a href={`#${cible}`} onClick={allerAuChamp(cible)}>
              {texte}
            </a>
          </li>
        ))}
      </ul>
    </div>
  );
}
