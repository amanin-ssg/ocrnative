import { BASE_URL } from "./playwright.config";

/** Échoue tout de suite, avec un message clair, si la démo n'est pas lancée. */
export default async function verifierDemoLancee(): Promise<void> {
  try {
    await fetch(BASE_URL, { signal: AbortSignal.timeout(5_000) });
  } catch (cause) {
    throw new Error(
      `La démo ne répond pas sur ${BASE_URL}. Lancez-la à la racine du dépôt avec ` +
        "« docker compose up --build --wait », ou indiquez son adresse dans BASE_URL.",
      { cause },
    );
  }
}
