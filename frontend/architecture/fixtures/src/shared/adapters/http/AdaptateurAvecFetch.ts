// Autorisé : l'adaptateur HTTP est le seul endroit où appeler fetch.
export const appeler = () => fetch("/api/sante");
