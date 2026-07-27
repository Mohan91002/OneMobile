# syntax=docker/dockerfile:1
# Build from the repo root:  docker build -f payment-service/Dockerfile -t onemobile/payment-service .

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY payment-service/pom.xml payment-service/
RUN mvn -q -pl payment-service -am -o dependency:go-offline || true
COPY common-lib/src common-lib/src
COPY payment-service/src payment-service/src
RUN mvn -q -pl payment-service -am -DskipTests package \
 && java -Djarmode=layertools -jar payment-service/target/*.jar extract --destination /app

# ---------- runtime stage (distroless, non-root) ----------
FROM gcr.io/distroless/java21-debian12:nonroot
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
EXPOSE 8083
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
