FROM eclipse-temurin:25-jre-alpine AS builder
WORKDIR /app
COPY target/hms-saas-0.1.0-SNAPSHOT.jar app.jar

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Create non-root user for runtime security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy JAR from builder
COPY --from=builder /app/app.jar app.jar

# Set ownership
RUN chown -R appuser:appgroup /app

# Use non-root user
USER appuser

# Spring Boot actuator health endpoint
EXPOSE 8080

# JVM optimization arguments for Cloud Run
ENV JAVA_OPTS="-Xmx256m -Xms128m -XX:MaxRAMFraction=1 -XX:+UseContainerSupport"

# Entry point
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8080/actuator/health || exit 1
