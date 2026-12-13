# Ship Desk (Java). Build:  docker build -f deploy/Dockerfile --build-arg APP_VERSION=0.1.0 --build-arg APP_COMMIT=$(git rev-parse --short HEAD) -t ship-desk .
# Run from the ch19-ship-desk folder. NOT tried by the author: check the image tags against what Docker Hub offers today.

FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY final/ final/
COPY samples/ samples/
WORKDIR /src/final
RUN chmod +x gradlew && ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:25-jre
RUN useradd --system --create-home --uid 10001 app
WORKDIR /app
COPY --from=build /src/final/build/libs/*.jar /app/app.jar
COPY --from=build /src/samples /app/samples
COPY deploy/entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh && mkdir -p /app/runs && chown -R app /app
ARG APP_VERSION=dev
ARG APP_COMMIT=unknown
ENV APP_VERSION=$APP_VERSION APP_COMMIT=$APP_COMMIT SEARCH_SAMPLES=/app/samples AGENT_RUNS_DIR=/app/runs
USER app
# The entrypoint runs config-check first and stops if a setting is wrong.
ENTRYPOINT ["/app/entrypoint.sh"]
CMD ["version"]
