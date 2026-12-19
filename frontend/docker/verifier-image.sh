#!/usr/bin/env sh
# Vérifie l'image Docker du front (US-4.2), lancée seule, sans backend :
#   repli SPA, surface Actuator, en-têtes de cache et de sécurité, compression, non root.
# Le backend est volontairement injoignable (BACKEND_ORIGIN vers un port fermé) :
# /api/ et /actuator/health doivent donc répondre 502, preuve qu'ils sont transmis au backend.
# Un second front vise un « backend » figé, qui accepte la connexion sans jamais répondre :
# nginx doit abandonner /actuator/health en moins de 5 s (#35).
# Les scénarios avec le vrai backend sont couverts par l'e2e (US-4.4).
# Usage : frontend/docker/verifier-image.sh   (Docker et curl requis)
#   CONSTRUIRE=non IMAGE=<tag> frontend/docker/verifier-image.sh : vérifie une image déjà construite
set -eu

IMAGE=${IMAGE:-ocrnative-frontend:verification}
CONTENEUR=ocrnative-verification-frontend
CONTENEUR_MUET=ocrnative-verification-frontend-backend-muet
BACKEND_MUET=ocrnative-verification-backend-arrete
RESEAU_MUET=ocrnative-verification-reseau
DOSSIER_FRONT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
ERREURS=0

nettoyer() {
  docker rm -f "$CONTENEUR" "$CONTENEUR_MUET" "$BACKEND_MUET" >/dev/null 2>&1 || true
  docker network rm "$RESEAU_MUET" >/dev/null 2>&1 || true
}
trap nettoyer EXIT
nettoyer

if [ "${CONSTRUIRE:-oui}" = oui ]; then
  echo "Construction de l'image (nginx -t inclus)"
  docker build --tag "$IMAGE" "$DOSSIER_FRONT"
fi

docker run --detach --name "$CONTENEUR" --publish 127.0.0.1::8080 \
  -e BACKEND_ORIGIN=http://127.0.0.1:9 "$IMAGE" >/dev/null
docker network create "$RESEAU_MUET" >/dev/null
docker run --detach --name "$BACKEND_MUET" --network "$RESEAU_MUET" --network-alias backend --no-healthcheck \
  --entrypoint sh "$IMAGE" -c 'sleep infinity | nc -l -p 8080' >/dev/null
docker run --detach --name "$CONTENEUR_MUET" --network "$RESEAU_MUET" --publish 127.0.0.1::8080 \
  "$IMAGE" >/dev/null

etat=""
for _ in $(seq 1 30); do
  etat=$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}sans-healthcheck{{end}}' "$CONTENEUR")
  [ "$etat" = healthy ] && break
  [ "$etat" = sans-healthcheck ] && break
  sleep 1
done
URL="http://$(docker port "$CONTENEUR" 8080/tcp | head -n 1)"

verifier() { # libellé, valeur obtenue, valeur attendue
  if [ "$2" = "$3" ]; then
    echo "  ok      $1"
  else
    echo "  ÉCHEC   $1 : obtenu « $2 », attendu « $3 »"
    ERREURS=$((ERREURS + 1))
  fi
}
statut() { curl -s -o /dev/null -w '%{http_code}' "$URL$1"; }
entete() { # chemin, en-tête (en minuscules), [options curl]
  chemin=$1; nom=$2; shift 2
  curl -s -o /dev/null -D - "$@" "$URL$chemin" | tr -d '\r' \
    | awk -v nom="$nom" 'tolower($1) == nom ":" { sub(/^[^:]*: */, ""); print; exit }'
}
contient_racine() { curl -s "$URL$1" | grep -q '<div id="root">' && echo oui || echo non; }

echo "Conteneur et santé"
verifier "healthcheck Docker" "$etat" healthy
verifier "utilisateur non root" "$(docker exec "$CONTENEUR" sh -c '[ "$(id -u)" != 0 ] && echo oui || echo non')" oui

echo "Repli SPA"
verifier "/ sert l'application" "$(statut /)/$(contient_racine /)" 200/oui
verifier "/agent rechargé sert l'application" "$(statut /agent)/$(contient_racine /agent)" 200/oui
# « soft 404 » assumé pour le POC : la page 404 de l'application, avec un code 200
verifier "adresse inconnue sert l'application" "$(statut /adresse-inexistante)/$(contient_racine /adresse-inexistante)" 200/oui

echo "Surface du backend"
verifier "/actuator/health transmis au backend (502 sans backend)" "$(statut /actuator/health)" 502
verifier "/api/ transmis au backend (502 sans backend)" "$(statut /api/dossiers)" 502
URL_MUET="http://$(docker port "$CONTENEUR_MUET" 8080/tcp | head -n 1)"
# code HTTP et « rapide » si la réponse arrive en moins de 5 s (curl abandonne à 15 s)
reponse_muet=$(curl -s -o /dev/null -m 15 -w '%{http_code} %{time_total}' "$URL_MUET/actuator/health" || true)
verifier "backend muet : 504 en moins de 5 s (#35)" \
  "$(echo "$reponse_muet" | awk '{ print $1 "/" ($2 < 5 ? "rapide" : "lent " $2 "s") }')" 504/rapide
# Taille des envois (#58) : au-delà de client_max_body_size, nginx répond lui-même 413, en JSON, sans backend.
ENVOI_LOURD=$(mktemp)
head -c $((12 * 1024 * 1024)) /dev/zero > "$ENVOI_LOURD"
reponse_lourde=$(curl -s -w '\n%{http_code}' -H 'Content-Type: multipart/form-data; boundary=x' \
  --data-binary "@$ENVOI_LOURD" "$URL/api/dossiers")
rm -f "$ENVOI_LOURD"
verifier "envoi de 12 Mo : 413 par nginx" "$(echo "$reponse_lourde" | tail -n 1)" 413
verifier "envoi de 12 Mo : erreur FICHIER_TROP_LOURD en JSON" "$(echo "$reponse_lourde" | head -n 1)" \
  '{"erreurs":[{"champ":"fichier","code":"FICHIER_TROP_LOURD"}]}'
ENVOI_MAX=$(mktemp)
head -c $((10 * 1024 * 1024)) /dev/zero > "$ENVOI_MAX"
verifier "envoi de 10 Mo : transmis au backend (502 sans backend)" \
  "$(curl -s -o /dev/null -w '%{http_code}' -H 'Content-Type: multipart/form-data; boundary=x' --data-binary "@$ENVOI_MAX" "$URL/api/dossiers")" 502
rm -f "$ENVOI_MAX"
verifier "/actuator/env non exposé" "$(statut /actuator/env)" 404
verifier "/actuator non exposé" "$(statut /actuator)" 404
verifier "/actuator/health/db non exposé" "$(statut /actuator/health/db)" 404

echo "Cache"
ASSET=$(curl -s "$URL/" | grep -o '/assets/[^"]*\.js' | head -n 1)
verifier "index.html sans cache" "$(entete / cache-control)" no-cache
verifier "asset haché en cache long" "$(entete "$ASSET" cache-control)" "public, max-age=31536000, immutable"
verifier "asset absent : 404, pas index.html" "$(statut /assets/inexistant-1234.js)" 404
verifier "404 d'asset jamais mise en cache" "$(entete /assets/inexistant-1234.js cache-control)" no-store
verifier "revalidation 304 d'un asset garde le cache long" \
  "$(entete "$ASSET" cache-control -H "If-None-Match: $(entete "$ASSET" etag)")" "public, max-age=31536000, immutable"
verifier "ressources DSFR en cache 7 jours" "$(entete /dsfr/dsfr.min.css cache-control)" "public, max-age=604800"

echo "Sécurité et compression"
verifier "X-Content-Type-Options" "$(entete / x-content-type-options)" nosniff
verifier "Referrer-Policy" "$(entete / referrer-policy)" same-origin
verifier "X-Frame-Options" "$(entete / x-frame-options)" DENY
verifier "version de nginx masquée" "$(entete / server)" nginx
verifier "JavaScript compressé (gzip)" "$(entete "$ASSET" content-encoding -H 'Accept-Encoding: gzip')" gzip

if [ "$ERREURS" -ne 0 ]; then
  echo "$ERREURS vérification(s) en échec." >&2
  docker logs "$CONTENEUR" 2>&1 | tail -20 >&2
  exit 1
fi
echo "Image front vérifiée."
