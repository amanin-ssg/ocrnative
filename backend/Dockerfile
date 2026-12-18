# syntax=docker/dockerfile:1
# Image du backend (US-4.1) : build Maven, puis exécution sur JRE, sans root.

# ---- Build : JDK 25, jar Spring Boot extrait en couches ----
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /build

# Sources sans target/ (voir .dockerignore). Le dépôt Maven local est un cache BuildKit :
# les dépendances ne sont téléchargées qu'une fois, même quand le code change.
COPY . .

# Les tests tournent en CI (./mvnw verify) : Testcontainers ne peut pas tourner dans un docker build.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -DskipTests package \
 && java -Djarmode=tools -jar infrastructure/target/infrastructure-*.jar \
        extract --layers --launcher --destination /build/extrait

# ---- Exécution : JRE 25, utilisateur dédié ----
FROM eclipse-temurin:25-jre-alpine

ARG UID=10001
RUN addgroup -S -g "$UID" ocrnative \
 && adduser -S -D -H -u "$UID" -G ocrnative ocrnative \
 && mkdir -p /var/lib/ocrnative/documents \
 && chown -R ocrnative:ocrnative /var/lib/ocrnative

WORKDIR /app
# Des moins aux plus souvent modifiées : seules les dernières couches changent d'un build à l'autre.
COPY --from=build /build/extrait/dependencies/ ./
COPY --from=build /build/extrait/spring-boot-loader/ ./
COPY --from=build /build/extrait/snapshot-dependencies/ ./
COPY --from=build /build/extrait/application/ ./

USER ocrnative
EXPOSE 8080

# Base de données : DATABASE_URL, DATABASE_USERNAME, DATABASE_PASSWORD (voir application.yml).

# Le statut agrégé inclut la base : « healthy » signifie application et base disponibles.
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health > /dev/null || exit 1

# Option de mémoire dans la commande : JAVA_TOOL_OPTIONS et JDK_JAVA_OPTIONS afficheraient
# « Picked up … » sur stderr à chaque lancement de java. JAVA_TOOL_OPTIONS reste utilisable pour surcharger.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
