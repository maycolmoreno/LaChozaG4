# Web de La Choza (consumochoza). Se construye dentro de Docker: no hace falta tener Java ni Maven instalados.

# ── Etapa 1: compilar ───────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17 AS compilar
WORKDIR /origen
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ── Etapa 2: ejecutar ───────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --create-home app
WORKDIR /app
COPY --from=compilar /origen/target/*.jar app.jar
USER app

ENV TZ=America/Guayaquil \
    JAVA_TOOL_OPTIONS="-Duser.timezone=America/Guayaquil -XX:MaxRAMPercentage=70"

EXPOSE 8085
HEALTHCHECK --interval=20s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://localhost:8085/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
