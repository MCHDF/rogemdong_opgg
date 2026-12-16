# syntax=docker/dockerfile:1

# Build once on the runner's own architecture: the output is JVM bytecode, the same for every platform.
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon installDist

FROM eclipse-temurin:21-jre
COPY --from=build /src/build/install/mcutil-web /app
# The plugin's folder (plugins/util) is mounted here; see compose.yaml.
ENV MCUTIL_DB=/data/dungeon.db \
    HOST=0.0.0.0 \
    PORT=7070
EXPOSE 7070
ENTRYPOINT ["/app/bin/mcutil-web"]
