FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
# Warm the dependency layer before the sources land, so code changes don't re-resolve.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
# Traces only. Metrics come from Micrometer's own OTLP registry; letting the agent export metrics
# too would publish the JVM twice under two naming schemes. Pinned, so rebuilding a tag is stable.
ADD https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v2.20.1/opentelemetry-javaagent.jar /app/otel-agent.jar
RUN chmod 0644 /app/otel-agent.jar
COPY --from=build /build/target/roomie-backend-*.jar app.jar
EXPOSE 8080
# The agent is inert without OTEL_EXPORTER_OTLP_ENDPOINT, so `docker run` behaves as before.
# -Dotel.metrics.exporter=none must be a system property: Boot reads the env var form too and
# would switch off its own Micrometer exporter with it.
ENTRYPOINT ["java", "-javaagent:/app/otel-agent.jar", "-Dotel.metrics.exporter=none", "-jar", "/app/app.jar"]
