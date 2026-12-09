# syntax=docker/dockerfile:1
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
# Shared ~/.m2 cache across builds + retry script + Central mirror (.m2/settings.xml):
# resilient to transient DNS/connection failures to Maven Central.
RUN --mount=type=cache,target=/root/.m2 sh docker-maven-build.sh discovery-service

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S revisia && adduser -S revisia -G revisia
WORKDIR /app
COPY --from=build /workspace/discovery-service/target/discovery-service-1.0.0.jar /app/app.jar
USER revisia
EXPOSE 8761
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
