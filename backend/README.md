# Backend ocrnative

Java 25, Spring Boot 4, PostgreSQL. Architecture hexagonale en trois modules Maven :

| Module | Rôle | Dépendances |
|---|---|---|
| `domain` | Modèle métier, Java pur | aucune |
| `application` | Cas d'usage, ports entrants (`port.in`) et sortants (`port.out`) | `domain` |
| `infrastructure` | Adaptateurs (web, persistance JDBC), assemblage Spring Boot, migrations Flyway | `application` |

Les règles d'architecture sont vérifiées par ArchUnit (`HexagonalArchitectureTest`),
et un test négatif prouve qu'elles détectent une classe fautive.

## Conventions

- **Domaine en liste blanche** : `fr.ocrnative.domain` ne dépend que du JDK (`java..`) et de lui-même.
- **Assemblage des cas d'usage** : `@SpringBootApplication` vit dans `fr.ocrnative.infrastructure` et ne scanne
  volontairement pas `fr.ocrnative.application`, qui reste sans Spring. Les cas d'usage sont déclarés en `@Bean`
  dans une `@Configuration` de l'infrastructure.
- **Tests d'intégration** : annoter les `*IT` avec `@IntegrationTest` (port aléatoire + PostgreSQL Testcontainers),
  pour que tous partagent le même contexte Spring et le même conteneur.
- **Image PostgreSQL** : `postgres:17-alpine`, définie dans `PostgresTestcontainersConfiguration`.
  Le `docker-compose.yml` de la démo doit utiliser la même image.

## Tests

```bash
./mvnw verify
```

- `*Test` : tests unitaires (Surefire)
- `*IT` : tests d'intégration (Failsafe), avec PostgreSQL lancé par Testcontainers : Docker doit tourner.

## Lancer l'application

Il faut une base PostgreSQL ; par défaut `jdbc:postgresql://localhost:5432/ocrnative`
(utilisateur et mot de passe `ocrnative`), modifiable par `DATABASE_URL`,
`DATABASE_USERNAME` et `DATABASE_PASSWORD`.

```bash
./mvnw -pl infrastructure -am spring-boot:run
```

Santé : http://localhost:8080/actuator/health
