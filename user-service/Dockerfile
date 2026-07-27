# syntax=docker/dockerfile:1
# Build from the repo root:  docker build -f user-service/Dockerfile -t onemobile/user-service .

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY user-service/pom.xml user-service/
RUN mvn -q -pl user-service -am -o dependency:go-offline || true
COPY common-lib/src common-lib/src
COPY user-service/src user-service/src
RUN mvn -q -pl user-service -am -DskipTests package \
 && java -Djarmode=layertools -jar user-service/target/*.jar extract --destination /app

# ---------- runtime stage (distroless, non-root) ----------
FROM gcr.io/distroless/java25-debian12:nonroot
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
EXPOSE 8081
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
