# interviewprep/sandbox-java:21
# Only the JDK, GNU time and the per-test runner. No package manager cache, no shell profile, no network tools.
# Build from the sandbox/ directory:  docker build -f java/Dockerfile -t interviewprep/sandbox-java:21 .
FROM eclipse-temurin:21-jdk-noble

RUN apt-get update \
 && apt-get install -y --no-install-recommends time \
 && rm -rf /var/lib/apt/lists/* \
 # The base image ships an "ubuntu" user with UID 1000; replace it with an explicit sandbox user.
 && (userdel -r ubuntu 2>/dev/null || true) \
 && groupadd --gid 1000 sandbox \
 && useradd --uid 1000 --gid 1000 --no-create-home --home-dir /sandbox --shell /usr/sbin/nologin sandbox

COPY run.sh hold.sh /opt/sandbox/
# Strip CR in case the script was checked out with Windows line endings.
RUN sed -i 's/\r$//' /opt/sandbox/*.sh && chmod 0555 /opt/sandbox/*.sh

ENV LANG=C.UTF-8
USER 1000:1000
WORKDIR /sandbox
CMD ["/opt/sandbox/hold.sh", "60"]
