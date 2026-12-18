// Fautif : un composant appelle le backend sans passer par le port.
export async function chargerDossier() {
  const reponse = await fetch("/api/dossiers/1");
  return reponse.json();
}
