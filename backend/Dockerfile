# Multi-stage Docker build for MediIntel Spring Boot Backend (Java 21+)
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S mediintel && adduser -S mediintel -G mediintel
COPY --from=builder /app/target/*.jar app.jar
USER mediintel

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java -Xmx300m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC -jar /app/app.jar"]
