/**
 * Taille maximale du fichier déposé, alignée sur le backend (OCRNATIVE_DEPOT_TAILLE_MAX, 10 Mo
 * par défaut, en base 1024). Seule source de cette valeur côté front : l'aide et le message de
 * FICHIER_TROP_LOURD la reçoivent en paramètre.
 */
export const TAILLE_MAX_DEPOT = 10 * 1024 * 1024;
