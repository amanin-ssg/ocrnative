import { describe, expect, it } from "vitest";
import type { BackendGateway, EtatService } from "../../shared/backend/BackendGateway";

/**
 * Suite de tests du port, jouée par chaque implémentation (faux en mémoire,
 * adaptateur HTTP) : elles doivent se comporter de la même façon.
 *
 * @param preparer met le backend (réel ou simulé) dans l'état voulu et renvoie
 * la passerelle à tester.
 */
export function verifierContratBackendGateway(
  nom: string,
  preparer: (etat: EtatService) => BackendGateway,
) {
  describe(`${nom} respecte le contrat de BackendGateway`, () => {
    it.each<EtatService>(["disponible", "indisponible", "injoignable"])(
      "renvoie « %s » quand le service est dans cet état",
      async (etat) => {
        const gateway = preparer(etat);

        await expect(gateway.etatDuService()).resolves.toBe(etat);
      },
    );
  });
}
