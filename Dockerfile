# Multi-stage build for Flood Rescue & Resource Allocation System
FROM maven:3.9.6-eclipse-temurin-21-alpine AS build
WORKDIR /app

# Copy POM and dependencies definition
COPY pom.xml .

# Download dependencies in offline layer
RUN mvn dependency:go-offline -B || true

# Copy source code and build production fat JAR
COPY src ./src
RUN mvn clean package -DskipTests

# Runtime image with lightweight JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create non-privileged user for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

# Copy built artifact from build stage
COPY --from=build /app/target/flood-rescue-system-0.0.1-SNAPSHOT.jar app.jar

# Dynamic port binding for Cloud platforms (Render, Railway, Cloud Run use $PORT)
ENV PORT=8080
ENV SPRING_PROFILES_ACTIVE=preview

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT} -Dspring.profiles.active=${SPRING_PROFILES_ACTIVE} -jar app.jar"]

