# Shared multi-stage Dockerfile for every Spring Boot module.
# Build from the repo root:
#   docker build -f deploy/docker/java-service.Dockerfile \
#     --build-arg MODULE=auth-service -t equitrack/auth-service:dev .
ARG MAVEN_IMAGE=maven:3.9-eclipse-temurin-21
ARG RUNTIME_IMAGE=eclipse-temurin:21-jre

FROM ${MAVEN_IMAGE} AS build
ARG MODULE
WORKDIR /workspace
COPY pom.xml ./
COPY auth-service/pom.xml auth-service/
COPY gateway-service/pom.xml gateway-service/
COPY asset-core-service/pom.xml asset-core-service/
COPY asset-audit-service/pom.xml asset-audit-service/
COPY depreciation-engine/pom.xml depreciation-engine/
COPY coverage-report/pom.xml coverage-report/
RUN mvn -B -pl :${MODULE} -am dependency:go-offline -DskipTests
COPY . .
RUN mvn -B -pl :${MODULE} -am package -DskipTests \
 && cp ${MODULE}/target/${MODULE}-*.jar /workspace/app.jar

FROM ${RUNTIME_IMAGE}
ARG MODULE
ENV MODULE=${MODULE}
WORKDIR /app
RUN useradd -r -u 1001 spring
USER spring
COPY --from=build /workspace/app.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
