# Multi-stage build for Spring Boot backend (Java 17, tuned for 512 MB container)
FROM maven:3.9.16-eclipse-temurin-17-alpine AS builder
WORKDIR /app
COPY pom.xml maven-settings.xml ./
COPY src/main ./src/main
RUN mvn -s /app/maven-settings.xml -B --no-transfer-progress -Dmaven.test.skip=true package

# Runtime stage
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=65.0 -XX:InitialRAMPercentage=25.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
