# syntax=docker/dockerfile:1
# Image du front (US-4.2) : build Vite sur Node 24, puis nginx non root.

# ---- Build ----
FROM node:24-alpine AS build
WORKDIR /app

# Dépendances d'abord : cette couche ne change que si package-lock.json change.
# Le postinstall copie le DSFR dans public/ et réécrit les liens de index.html.
COPY package.json package-lock.json .npmrc index.html ./
COPY public/ public/
RUN --mount=type=cache,target=/root/.npm npm ci

COPY . .
RUN npm run build

# ---- Exécution ----
FROM nginxinc/nginx-unprivileged:1.31-alpine

# Rendu au démarrage par l'entrypoint de l'image (envsubst sur /etc/nginx/templates).
ENV BACKEND_ORIGIN=http://backend:8080
# Taille maximale d'une requête : fichier de 10 Mo plus 1 Mo de marge (#58).
ENV TAILLE_MAX_REQUETE=11m
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

# Valide la configuration dès le build. Le backend est remplacé par une adresse locale,
# car l'hôte « backend » n'existe pas pendant le build ; le rendu réel a lieu au démarrage.
RUN BACKEND_ORIGIN=http://127.0.0.1:8081 envsubst '${BACKEND_ORIGIN} ${TAILLE_MAX_REQUETE}' \
      < /etc/nginx/templates/default.conf.template > /etc/nginx/conf.d/default.conf \
 && nginx -t

EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO /dev/null http://127.0.0.1:8080/ || exit 1
