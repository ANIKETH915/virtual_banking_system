# ============================================================================
# VirtualBank Backend — multi-stage build
# Stage 1 compiles the executable jar with Maven + JDK 17.
# Stage 2 runs it on a minimal JRE 17 image as a non-root user.
# Both stages pin Java 17 explicitly so the build matches pom.xml
# regardless of the Java version installed on the host machine.
# ============================================================================

# ---- Stage 1: Build ----
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build

# Copy only the POM first so dependency resolution is cached
# independently of source code changes.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

# Now copy the actual source and build the executable jar.
COPY src ./src
RUN mvn -q -B clean package -DskipTests

# ---- Stage 2: Runtime ----
FROM eclipse-temurin:17-jre-jammy AS runtime
WORKDIR /app

# Run as a non-root user.
RUN groupadd --system virtualbank \
    && useradd --system --gid virtualbank --no-create-home virtualbank

COPY --from=build /build/target/virtual-banking-system-1.0.0.jar app.jar
RUN chown virtualbank:virtualbank app.jar

USER virtualbank

# MaxRAMPercentage lets the JVM size its heap from the container's
# actual memory limit instead of the host's, which matters on
# Render's free tier (512MB).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
