# Multi-stage build for Team Task Manager Backend
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser
COPY --from=builder /app/target/team-task-manager-1.0.0.jar app.jar

ENV SPRING_PROFILES_ACTIVE=dev \
    APP_TIMEZONE=Asia/Kolkata

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

