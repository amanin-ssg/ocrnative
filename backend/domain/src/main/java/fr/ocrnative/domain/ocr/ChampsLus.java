package fr.ocrnative.domain.ocr;

/**
 * Les 6 champs comparés, tels que lus sur la carte. Le nom d'usage n'est pas lu (non comparé pour le POC).
 */
public record ChampsLus(ValeurLue nomDeNaissance, ValeurLue prenoms, ValeurLue dateDeNaissance,
                        ValeurLue lieuDeNaissance, ValeurLue numeroDocument, ValeurLue dateExpiration) {
}
