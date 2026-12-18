#!/usr/bin/env sh
# Vérifie l'image Docker du backend (US-4.1) :
#   1. elle se construit ;
#   2. le conteneur, branché sur un PostgreSQL, passe à « healthy » ;
#   3. /actuator/health renvoie UP ;
#   4. le processus ne tourne pas en root.
# Usage : backend/docker/verifier-image.sh   (depuis n'importe où ; Docker requis)
#   CONSTRUIRE=non IMAGE=<tag> backend/docker/verifier-image.sh : vérifie une image déjà construite
# Lancé en CI par le job e2e de ci.yml, sur l'image construite par docker compose.
set -eu

IMAGE=${IMAGE:-ocrnative-backend:verification}
RESEAU=ocrnative-verification
BASE=ocrnative-verification-postgres
BACKEND=ocrnative-verification-backend
DOSSIER_BACKEND=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
# Même image PostgreSQL que la démo et les tests : source unique dans docker-compose.yml.
IMAGE_POSTGRES=$(docker compose -f "$DOSSIER_BACKEND/../docker-compose.yml" config --images | grep '^postgres')

nettoyer() {
  docker rm -f "$BACKEND" "$BASE" >/dev/null 2>&1 || true
  docker network rm "$RESEAU" >/dev/null 2>&1 || true
}
echec() {
  echo "ÉCHEC : $1" >&2
  docker logs "$BACKEND" 2>&1 | tail -40 >&2 || true
  exit 1
}
trap nettoyer EXIT
nettoyer

if [ "${CONSTRUIRE:-oui}" = oui ]; then
  echo "1/4 Construction de l'image"
  docker build --tag "$IMAGE" "$DOSSIER_BACKEND"
else
  echo "1/4 Image existante : $IMAGE"
fi

echo "2/4 Démarrage avec PostgreSQL"
docker network create "$RESEAU" >/dev/null
docker run --detach --name "$BASE" --network "$RESEAU" \
  -e POSTGRES_DB=ocrnative -e POSTGRES_USER=ocrnative -e POSTGRES_PASSWORD=ocrnative \
  "$IMAGE_POSTGRES" >/dev/null
docker run --detach --name "$BACKEND" --network "$RESEAU" \
  -e DATABASE_URL=jdbc:postgresql://"$BASE":5432/ocrnative \
  -e DATABASE_USERNAME=ocrnative -e DATABASE_PASSWORD=ocrnative \
  "$IMAGE" >/dev/null

etat=""
for _ in $(seq 1 60); do
  etat=$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}sans-healthcheck{{end}}' "$BACKEND")
  [ "$etat" = healthy ] && break
  [ "$etat" = sans-healthcheck ] && echec "l'image ne déclare pas de HEALTHCHECK"
  sleep 2
done
[ "$etat" = healthy ] || echec "le conteneur n'est pas passé à healthy (état : $etat)"
echo "    healthy"

echo "3/4 Santé"
sante=$(docker exec "$BACKEND" wget -qO- http://localhost:8080/actuator/health) \
  || echec "/actuator/health ne répond pas"
[ "$sante" = '{"status":"UP"}' ] || echec "santé inattendue : $sante"
echo "    $sante"

echo "4/4 Utilisateur non root"
uid=$(docker exec "$BACKEND" id -u)
[ "$uid" != 0 ] || echec "le processus tourne en root"
echo "    uid $uid"

echo "Image backend vérifiée."
