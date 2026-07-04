# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy the wrapper and build files first so dependency resolution is cached
# across builds that only change application source.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN ./gradlew --version

COPY src ./src
RUN ./gradlew bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app
RUN addgroup -S lang-gram && adduser -S lang-gram -G lang-gram
COPY --from=build /workspace/build/libs/*.jar app.jar
USER lang-gram

EXPOSE 8080

# LanguageTool with en+de+fr loaded typically needs a few GB of resident heap.
# -Xmx2g is a floor to start from, not a target: load-test and tune before
# production, and give the container a memory limit comfortably above -Xmx
# (e.g. --memory=3g) to leave room for off-heap/native data structures.
ENV JAVA_OPTS="-Xms512m -Xmx2g"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=5 \
    CMD wget -q -O- http://localhost:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
