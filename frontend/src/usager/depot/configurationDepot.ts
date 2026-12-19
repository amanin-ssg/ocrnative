/**
 * Taille maximale du fichier déposé, alignée sur le backend (OCRNATIVE_DEPOT_TAILLE_MAX, 10 Mo
 * par défaut, en base 1024). Seule source de cette valeur côté front : l'aide et le message de
 * FICHIER_TROP_LOURD la reçoivent en paramètre.
 *
 * À changer avec OCRNATIVE_DEPOT_TAILLE_MAX : sinon le front annonce une autre limite que celle
 * du backend (qui reste seul juge). Suffisant pour le POC ; une variable de build VITE_… ou la
 * limite renvoyée par le backend avec son 413 (US-6.5) la garderait alignée.
 */
export const TAILLE_MAX_DEPOT = 10 * 1024 * 1024;
