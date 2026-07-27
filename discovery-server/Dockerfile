# syntax=docker/dockerfile:1
# Build context MUST be the repository root (multi-module build needs the parent POM + common-lib):
#   docker build -f discovery-server/Dockerfile -t onemobile/discovery-server .

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
# Cache dependencies first
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY discovery-server/pom.xml discovery-server/
RUN mvn -q -pl discovery-server -am -o dependency:go-offline || true
# Build
COPY common-lib/src common-lib/src
COPY discovery-server/src discovery-server/src
RUN mvn -q -pl discovery-server -am -DskipTests package \
 && java -Djarmode=layertools -jar discovery-server/target/*.jar extract --destination /app

# ---------- runtime stage (distroless, non-root) ----------
FROM gcr.io/distroless/java25-debian12:nonroot
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
EXPOSE 8761
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
