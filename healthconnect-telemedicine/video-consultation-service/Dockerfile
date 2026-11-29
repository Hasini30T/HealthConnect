# syntax=docker/dockerfile:1
# video-consultation-service  (Java 25, Spring Boot, Maven) - build context = this service folder
# ---------- stage 1: build the jar ----------
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- stage 2: small runtime image ----------
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --create-home hcuser
COPY --from=build /build/target/*.jar /app/app.jar
USER hcuser

# Render injects PORT at runtime (render.yaml sets it to 8086); application-prod.yml reads it.
ENV PORT=8086 \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:+UseSerialGC -XX:MaxRAMPercentage=70 -XX:TieredStopAtLevel=1"
EXPOSE 8086
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
