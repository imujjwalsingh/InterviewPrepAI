# interviewprep/sandbox-python:3.12
# Build from the sandbox/ directory:  docker build -f python/Dockerfile -t interviewprep/sandbox-python:3.12 .
FROM python:3.12-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends time \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --gid 1000 sandbox \
 && useradd --uid 1000 --gid 1000 --no-create-home --home-dir /sandbox --shell /usr/sbin/nologin sandbox

COPY run.sh hold.sh /opt/sandbox/
RUN sed -i 's/\r$//' /opt/sandbox/*.sh && chmod 0555 /opt/sandbox/*.sh

ENV PYTHONDONTWRITEBYTECODE=1 LANG=C.UTF-8
USER 1000:1000
WORKDIR /sandbox
CMD ["/opt/sandbox/hold.sh", "60"]
