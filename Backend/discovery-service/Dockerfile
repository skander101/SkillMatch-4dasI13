FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY Backend/discovery-service/pom.xml Backend/discovery-service/pom.xml
RUN mvn -q -f Backend/discovery-service/pom.xml -DskipTests dependency:go-offline
COPY Backend/discovery-service Backend/discovery-service
RUN mvn -q -f Backend/discovery-service/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/Backend/discovery-service/target/*.jar app.jar
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
