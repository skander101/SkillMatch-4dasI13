FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY Backend/api-gateway/pom.xml Backend/api-gateway/pom.xml
RUN mvn -q -f Backend/api-gateway/pom.xml -DskipTests dependency:go-offline
COPY Backend/api-gateway Backend/api-gateway
RUN mvn -q -f Backend/api-gateway/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/Backend/api-gateway/target/*.jar app.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
