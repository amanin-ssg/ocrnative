import { useCallback, useEffect, useId, useRef, useState } from "react";
import type { DetailDossier } from "../../shared/dossiers/ConsultationDossier";
import { alternativeDuDocument, MENTIONS_DU_TYPE } from "./libellesDuDetail";
import { useDocumentDuDossier } from "./useDocumentDuDossier";

/**
 * Zone « Document déposé » (US-11.5) : le recto, sa mention de type et « Agrandir le document ».
 * Une pièce introuvable ou une panne reste dans cette zone : la comparaison reste utilisable.
 */
export function DocumentDuDossier({ dossier }: { dossier: DetailDossier }) {
  const { data, refetch } = useDocumentDuDossier(dossier.numero);
  const titre = useId();
  const titreRef = useRef<HTMLHeadingElement>(null);
  // « Réessayer » disparaît quand le document arrive : le focus revient au titre de la zone (#129).
  const focusARendreRef = useRef(false);
  useEffect(() => {
    if (!focusARendreRef.current) return;
    focusARendreRef.current = false;
    const actif = document.activeElement;
    if (actif === null || actif === document.body) titreRef.current?.focus();
  }, [data]);

  return (
    <section
      aria-labelledby={titre}
      className="fr-p-2w"
      style={{ border: "1px solid var(--border-default-grey)" }}
    >
      <h2 id={titre} ref={titreRef} tabIndex={-1} className="fr-h6 fr-mb-2w">
        Document déposé
      </h2>
      {data === undefined ? (
        <p role="status" className="fr-text--sm fr-mb-0">
          Chargement du document…
        </p>
      ) : data.issue === "introuvable" ? (
        <div className="fr-alert fr-alert--error fr-alert--sm" role="status">
          <p className="fr-alert__title">Le document déposé est introuvable</p>
          <p>Il n'est plus dans le stockage. La comparaison reste consultable.</p>
        </div>
      ) : data.issue === "panne" ? (
        <div className="fr-alert fr-alert--error fr-alert--sm" role="alert">
          <p className="fr-alert__title">Le document n'a pas pu être affiché</p>
          <p>Le service ne répond pas. Réessayez dans quelques instants.</p>
          <button
            type="button"
            className="fr-btn fr-btn--sm fr-mt-1w"
            onClick={() => {
              focusARendreRef.current = true;
              void refetch();
            }}
          >
            Réessayer
          </button>
        </div>
      ) : (
        <Recto image={data.image} dossier={dossier} />
      )}
    </section>
  );
}

function Recto({ image, dossier }: { image: Blob; dossier: DetailDossier }) {
  const urlDuRecto = useRef<string | null>(null);
  const [urlAgrandie, setUrlAgrandie] = useState<string | null>(null);
  const agrandir = useRef<HTMLButtonElement>(null);
  const alternative = alternativeDuDocument(dossier);

  // L'URL d'objet vit avec l'image affichée : créée à son montage, libérée à son retrait.
  const afficher = useCallback(
    (img: HTMLImageElement | null) => {
      if (img === null) return;
      const url = URL.createObjectURL(image);
      img.src = url;
      urlDuRecto.current = url;
      return () => {
        URL.revokeObjectURL(url);
        urlDuRecto.current = null;
      };
    },
    [image],
  );

  return (
    <>
      <img
        ref={afficher}
        alt={alternative}
        style={{ display: "block", width: "100%", height: "auto" }}
      />
      <div
        className="fr-mt-2w"
        style={{ display: "flex", flexWrap: "wrap", gap: "0.75rem", alignItems: "center" }}
      >
        <button
          ref={agrandir}
          type="button"
          className="fr-btn fr-btn--secondary fr-btn--sm"
          onClick={() => {
            setUrlAgrandie(urlDuRecto.current);
          }}
        >
          Agrandir le document
        </button>
        <span className="fr-text--xs fr-mb-0" style={{ color: "var(--text-mention-grey)" }}>
          {MENTIONS_DU_TYPE[dossier.typePiece]}
        </span>
      </div>
      {urlAgrandie !== null && (
        <FenetreAgrandie
          url={urlAgrandie}
          alternative={alternative}
          numero={dossier.numero}
          fermer={() => {
            setUrlAgrandie(null);
            agrandir.current?.focus();
          }}
        />
      )}
    </>
  );
}

/**
 * Fenêtre modale native (`showModal` : le reste de la page est inerte) aux couleurs du DSFR.
 * Elle n'est pas confiée au JavaScript du DSFR, pour que l'état, Échap et le retour du focus
 * restent dans React et soient testables. Même URL d'objet : aucun second téléchargement.
 */
function FenetreAgrandie({
  url,
  alternative,
  numero,
  fermer,
}: {
  url: string;
  alternative: string;
  numero: string;
  fermer: () => void;
}) {
  const fenetre = useRef<HTMLDialogElement>(null);
  const boutonFermer = useRef<HTMLButtonElement>(null);
  const titre = useId();

  useEffect(() => {
    const dialogue = fenetre.current;
    dialogue?.showModal();
    boutonFermer.current?.focus();
    return () => dialogue?.close();
  }, []);

  // La fenêtre se ferme avant de rendre le focus : tant qu'elle est ouverte, la page est inerte.
  const fermerLaFenetre = () => {
    fenetre.current?.close();
    fermer();
  };

  return (
    <dialog
      ref={fenetre}
      aria-labelledby={titre}
      onCancel={(evenement) => {
        evenement.preventDefault();
        fermerLaFenetre();
      }}
      onKeyDown={(evenement) => {
        if (evenement.key !== "Escape") return;
        evenement.preventDefault();
        fermerLaFenetre();
      }}
      style={{
        width: "min(62.5rem, calc(100vw - 2rem))",
        maxWidth: "none",
        maxHeight: "calc(100vh - 2rem)",
        padding: "1.5rem 2rem 2rem",
        border: 0,
        background: "var(--background-default-grey)",
        color: "var(--text-default-grey)",
      }}
    >
      <div style={{ display: "flex", justifyContent: "flex-end" }}>
        <button
          ref={boutonFermer}
          type="button"
          className="fr-btn--close fr-btn"
          title="Fermer la fenêtre"
          onClick={fermerLaFenetre}
        >
          Fermer
        </button>
      </div>
      <h1 id={titre} className="fr-h4 fr-mb-2w">
        Document déposé – dossier {numero}
      </h1>
      <div
        tabIndex={0}
        role="group"
        aria-label="Image agrandie, défilable"
        style={{
          overflow: "auto",
          maxHeight: "calc(100vh - 14rem)",
          border: "1px solid var(--border-default-grey)",
        }}
      >
        <img
          src={url}
          alt={alternative}
          style={{ display: "block", minWidth: "100%", maxWidth: "none", height: "auto" }}
        />
      </div>
      <p className="fr-text--xs fr-mt-1w fr-mb-0" style={{ color: "var(--text-mention-grey)" }}>
        Défilez dans le cadre pour parcourir l'image ; le zoom du navigateur reste disponible.
      </p>
    </dialog>
  );
}
