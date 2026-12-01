# API de La Choza (pisip). Se construye dentro de Docker: no hace falta tener Java ni Maven instalados.

# ── Etapa 1: compilar ───────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17 AS compilar
WORKDIR /origen
# Primero solo el pom: las dependencias se descargan una vez y quedan en cache entre compilaciones
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ── Etapa 2: ejecutar ───────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --create-home app \
    && mkdir /datos && chown app /datos
WORKDIR /app
COPY --from=compilar /origen/target/*.jar app.jar
USER app

# Hora de Ecuador: la fecha de las facturas electronicas debe ser la de Ecuador, no la UTC.
ENV TZ=America/Guayaquil \
    JAVA_TOOL_OPTIONS="-Duser.timezone=America/Guayaquil -XX:MaxRAMPercentage=70"

# /datos guarda la llave maestra que cifra la firma electronica y la clave del correo (se conserva entre reinicios)
VOLUME /datos
EXPOSE 8081
HEALTHCHECK --interval=20s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
