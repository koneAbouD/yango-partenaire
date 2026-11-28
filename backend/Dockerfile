# syntax=docker/dockerfile:1
# Image de production du backend Partenaire (profil prod). Construite, poussée sur GHCR et déployée par
# .github/workflows/deploiement.yml ; lancée par compose.prod.yml (racine du dépôt). En développement, le
# backend se lance depuis l'IDE (profil dev).

###############################################
# Étape 1 — construction du jar (Maven, JDK 21) #
###############################################
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Dépendances dans une couche à part : reconstruction rapide si seul le code change.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

# Tests ignorés ici : ils passent dans la CI (mvn verify).
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q clean package -DskipTests

# Couches Spring Boot (dépendances, chargeur, application) pour le cache de l'image d'exécution.
RUN java -Djarmode=tools -jar target/partenaire-backend-*.jar extract --layers --launcher --destination target/extracted

###############################################
# Étape 2 — image d'exécution (JRE 21)        #
###############################################
FROM eclipse-temurin:21-jre-alpine AS runtime

# Utilisateur non root ; /data/documents sert au stockage sur fichiers (prospection.stockage=fichiers).
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /data/documents && chown -R app:app /data

WORKDIR /app

# Couches les moins volatiles d'abord.
COPY --from=build /build/target/extracted/dependencies/ ./
COPY --from=build /build/target/extracted/spring-boot-loader/ ./
COPY --from=build /build/target/extracted/snapshot-dependencies/ ./
COPY --from=build /build/target/extracted/application/ ./

USER app

EXPOSE 8080

# Fuseau JVM en UTC : le fuseau métier (Africa/Abidjan) est porté par le code (Horaires.FUSEAU_METIER).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Duser.timezone=UTC" \
    SPRING_PROFILES_ACTIVE=prod

# 127.0.0.1 et non localhost : le wget de busybox résoudrait ::1.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
