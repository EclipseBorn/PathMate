# Multi-stage production Dockerfile for PathMate Java 21 / Spring Boot 3.4
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw.cmd .
RUN apk add --no-cache maven && mvn -B dependency:go-offline
COPY src src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/pathmate-backend-1.0.0.jar app.jar
EXPOSE 5000
ENTRYPOINT ["java", "-Djava.net.preferIPv4Stack=true", "-Dserver.port=${PORT:-5000}", "-jar", "app.jar"]
