#!/usr/bin/env sh
# Tests de detecter-changements.sh (US-4.5) : quels jobs de la CI lancer selon les fichiers modifiés.
# Usage : .github/scripts/detecter-changements.test.sh   (lancé en CI par le job « changements »)
set -eu

SCRIPT="$(dirname -- "$0")/detecter-changements.sh"
ERREURS=0

cas() { # libellé, sortie attendue (backend frontend e2e), fichiers modifiés...
  libelle=$1; attendu=$2; shift 2
  obtenu=$(printf '%s\n' "$@" | sh "$SCRIPT" | sed 's/^[a-z0-9]*=//' | tr '\n' ' ' | sed 's/ $//')
  if [ "$obtenu" = "$attendu" ]; then
    echo "  ok      $libelle"
  else
    echo "  ÉCHEC   $libelle : obtenu « $obtenu », attendu « $attendu »"
    ERREURS=$((ERREURS + 1))
  fi
}

#   libellé                               backend frontend e2e     fichiers
cas "documentation seule"                 "false false false"      README.md
cas "aucun fichier"                       "false false false"
cas "front"                               "false true true"        frontend/src/main.tsx
cas "backend"                             "true false true"        backend/pom.xml
cas "e2e"                                 "false false true"       e2e/tests/fumee.spec.ts
cas "docker-compose (image Testcontainers)" "true false true"      docker-compose.yml
cas "compose de debug"                    "false false true"       compose.debug.yml
cas "README du front"                     "false true true"        frontend/README.md
cas "workflow de CI : tout"               "true true true"         .github/workflows/ci.yml
cas "scripts de CI : tout"                "true true true"         .github/scripts/detecter-changements.sh
cas ".gitattributes : tout"               "true true true"         .gitattributes
cas ".nvmrc racine : tout"                "true true true"         .nvmrc
cas "nom proche sans être un dossier"     "false false false"      frontend-notes.md backendlike.txt
cas "table des règles de saisie"         "true true true"         docs/regles-saisie-identite.csv
cas "table des règles de la pièce jointe"  "true true true"         docs/regles-piece-jointe.csv
cas "contrat d'API partagé front / back"   "true true true"         docs/contrat-liste-dossiers.json
cas "images de démo (empreintes du faux OCR)" "true false true"   demo/cartes/carte-conforme.png
cas "autre document de docs/"            "false false false"      docs/autre.md
cas "plusieurs zones"                     "true true true"         README.md backend/x frontend/y

if [ "$ERREURS" -ne 0 ]; then
  echo "$ERREURS cas en échec." >&2
  exit 1
fi
echo "Détection des changements vérifiée."
