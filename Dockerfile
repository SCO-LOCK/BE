FROM eclipse-temurin:21-jdk-noble AS builder
WORKDIR /workspace

COPY gradlew build.gradle settings.gradle ./
COPY gradle/wrapper/ gradle/wrapper/
COPY src/main/ src/main/
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
ENV TZ=UTC

COPY --from=builder /workspace/build/libs/*.jar app.jar

USER 10001:10001
EXPOSE 8081
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=3 \
    CMD curl -fsS "http://127.0.0.1:${PORT:-8081}/health" || exit 1

ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "app.jar"]
