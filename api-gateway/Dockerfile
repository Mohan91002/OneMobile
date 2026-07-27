# syntax=docker/dockerfile:1
# Build from the repo root:  docker build -f api-gateway/Dockerfile -t onemobile/api-gateway .

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY api-gateway/pom.xml api-gateway/
RUN mvn -q -pl api-gateway -am -o dependency:go-offline || true
COPY common-lib/src common-lib/src
COPY api-gateway/src api-gateway/src
RUN mvn -q -pl api-gateway -am -DskipTests package \
 && java -Djarmode=layertools -jar api-gateway/target/*.jar extract --destination /app

# ---------- runtime stage (distroless, non-root) ----------
FROM gcr.io/distroless/java21-debian12:nonroot
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
