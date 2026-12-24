FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY Backend/messagerie-service/pom.xml Backend/messagerie-service/pom.xml
RUN mvn -q -f Backend/messagerie-service/pom.xml -DskipTests dependency:go-offline
COPY Backend/messagerie-service Backend/messagerie-service
RUN mvn -q -f Backend/messagerie-service/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/Backend/messagerie-service/target/*.jar app.jar
# Port utilisé par le microservice Messagerie
EXPOSE 8086
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
