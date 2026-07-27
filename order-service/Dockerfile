# syntax=docker/dockerfile:1
# Build from the repo root:  docker build -f order-service/Dockerfile -t onemobile/order-service .

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY order-service/pom.xml order-service/
RUN mvn -q -pl order-service -am -o dependency:go-offline || true
COPY common-lib/src common-lib/src
COPY order-service/src order-service/src
RUN mvn -q -pl order-service -am -DskipTests package \
 && java -Djarmode=layertools -jar order-service/target/*.jar extract --destination /app

# ---------- runtime stage (distroless, non-root) ----------
FROM gcr.io/distroless/java25-debian12:nonroot
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
EXPOSE 8082
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
