#!/usr/bin/env sh
# Lit la liste des fichiers modifiés (un par ligne, sur l'entrée standard) et écrit
# backend=…, frontend=… et e2e=… (true/false), au format de $GITHUB_OUTPUT.
#   - la CI elle-même, .gitattributes et .nvmrc touchent tous les builds : tout est lancé ;
#   - docker-compose.yml compte pour le backend, car Testcontainers y lit l'image PostgreSQL ;
#   - les tables des règles (docs/regles-*.csv) et les contrats d'API (docs/contrat-*.json)
#     sont rejoués par JUnit et par Vitest ;
#   - les images de démo (demo/) sont reconnues par leur empreinte dans le faux fournisseur OCR du backend ;
#   - l'e2e traverse toute la démo : il tourne dès que le backend, le front, e2e/ ou un compose change.
set -eu

fichiers=$(cat)
touche() { printf '%s\n' "$fichiers" | grep -Eq "$1" && echo true || echo false; }

tout=$(touche '^(\.github/(workflows|scripts)/|\.gitattributes$|\.nvmrc$)')
regles='docs/(regles-[a-z-]+\.csv|contrat-[a-z-]+\.json)$'
backend=$(touche "^(backend/|demo/|docker-compose\\.yml$|$regles)")
frontend=$(touche "^(frontend/|$regles)")
e2e=$(touche "^(backend/|demo/|frontend/|e2e/|docker-compose\\.yml$|compose\\.debug\\.yml$|$regles)")

if [ "$tout" = true ]; then
  backend=true; frontend=true; e2e=true
fi

echo "backend=$backend"
echo "frontend=$frontend"
echo "e2e=$e2e"
