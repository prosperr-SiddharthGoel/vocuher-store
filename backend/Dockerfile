# --- Build stage: compile the Spring Boot jar ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# --- Run stage: small JRE image, non-root user ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app && mkdir -p /app/data && chown -R app /app
COPY --from=build /build/target/voucher-store-api-*.jar /app/app.jar
USER app

# Fit the JVM inside small (512 MB) free-tier containers.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
# Hosts like Render set PORT; the app falls back to 8080.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
