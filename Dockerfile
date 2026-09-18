# ------------------------------------------------------------------------------
# Build Stage: Compile and package the Spring Boot application using Maven & Java 17
# ------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy pom.xml and pre-fetch dependencies for efficient Docker layer caching
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy project source code
COPY src ./src

# Exclude static frontend files from backend container build so static/ is not bundled into the JAR
RUN rm -rf src/main/resources/static

# Build the executable Spring Boot JAR skipping tests
RUN mvn clean package -DskipTests -B

# ------------------------------------------------------------------------------
# Runtime Stage: Lightweight Eclipse Temurin JRE 17 runtime container
# ------------------------------------------------------------------------------
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

# Create a non-root system user and group for enhanced container security
RUN groupadd --system spring && useradd --system --gid spring spring

# Copy the generated JAR artifact from the builder stage
COPY --from=builder /app/target/virtual-banking-system-*.jar /app/app.jar

# Adjust file ownership to the non-root user
RUN chown -R spring:spring /app

# Switch to non-root user
USER spring:spring

# Default port configuration (overridden at runtime by Render via PORT environment variable)
ENV PORT=8080
EXPOSE 8080

# Run Spring Boot application
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
