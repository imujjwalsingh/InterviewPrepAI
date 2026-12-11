# syntax=docker/dockerfile:1
#
# One recipe for both services. Pick the service with --target and the matching MODULE:
#   docker build --target interview-service --build-arg MODULE=interview-service -t interviewprep/interview-service .
#   docker build --target execution-worker  --build-arg MODULE=execution-worker  -t interviewprep/execution-worker .
# docker-compose.yml does this for you.

ARG MODULE=interview-service

# ---- Build: compile the module (and the contract it depends on), split the fat jar into layers ----
FROM eclipse-temurin:21-jdk-noble AS build
ARG MODULE
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY execution-contract/pom.xml execution-contract/pom.xml
COPY execution-worker/pom.xml execution-worker/pom.xml
COPY interview-service/pom.xml interview-service/pom.xml
COPY execution-contract/src execution-contract/src
COPY execution-worker/src execution-worker/src
COPY interview-service/src interview-service/src
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw && chmod +x mvnw \
 && ./mvnw -B -q -pl "${MODULE}" -am package -DskipTests \
 && cp "${MODULE}"/target/"${MODULE}"-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---- interview-service: JRE only, non-root ----
FROM eclipse-temurin:21-jre-noble AS interview-service
RUN groupadd --system app && useradd --system --gid app --home-dir /app app
WORKDIR /app
# Layers from least to most frequently changing, so a code change only rebuilds the last one.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]

# ---- execution-worker: JRE + docker CLI ----
# It drives the host's Docker daemon through the mounted socket to start sibling sandbox containers.
# The socket is root-equivalent on the host, which is why sandboxes never get bind mounts and why production
# should put a docker-socket-proxy (containers/exec APIs only) or rootless Docker in front of it. See docs/HLD.md §5.
FROM eclipse-temurin:21-jre-noble AS execution-worker
COPY --from=docker:29-cli /usr/local/bin/docker /usr/local/bin/docker
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
EXPOSE 8081
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
