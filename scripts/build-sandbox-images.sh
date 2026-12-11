#!/usr/bin/env bash
# Builds the sandbox images the execution worker runs candidate code in.
#   ./scripts/build-sandbox-images.sh            # java + python
#   ./scripts/build-sandbox-images.sh java       # only java
set -euo pipefail

cd "$(dirname "$0")/../sandbox"
if [[ $# -eq 0 ]]; then targets=(java python); else targets=("$@"); fi

for t in "${targets[@]}"; do
  case "$t" in
    java)   tag="interviewprep/sandbox-java:21" ;;
    python) tag="interviewprep/sandbox-python:3.12" ;;
    *) echo "unknown target: $t (use java|python)"; exit 1 ;;
  esac
  echo ">> building $tag"
  docker build -f "$t/Dockerfile" -t "$tag" .
done

echo ">> done"
docker images --format '{{.Repository}}:{{.Tag}}  {{.Size}}' | grep interviewprep/sandbox
