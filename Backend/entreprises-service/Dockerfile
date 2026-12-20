FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY Backend/entreprises-service/pom.xml Backend/entreprises-service/pom.xml
RUN mvn -q -f Backend/entreprises-service/pom.xml -DskipTests dependency:go-offline
COPY Backend/entreprises-service Backend/entreprises-service
RUN mvn -q -f Backend/entreprises-service/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/Backend/entreprises-service/target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
