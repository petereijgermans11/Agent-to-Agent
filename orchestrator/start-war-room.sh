#!/usr/bin/env bash
set -euo pipefail

JAVA25=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home/bin/java
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

MIN_NODE="22.12.0"
CURRENT_NODE="$(node -v 2>/dev/null | sed 's/^v//')"

version_ge() {
  [ "$(printf '%s\n' "$1" "$2" | sort -V | head -n1)" = "$2" ]
}

if [ -n "${CURRENT_NODE:-}" ] && version_ge "$CURRENT_NODE" "$MIN_NODE"; then
  echo "Building Angular frontend..."
  cd "$SCRIPT_DIR/frontend"
  npm run build:orchestrator --silent
  cd "$SCRIPT_DIR"
else
  echo "Skipping Angular build (Node >= $MIN_NODE required for Angular 21, current: ${CURRENT_NODE:-not installed})."
  echo "Using existing frontend assets in src/main/resources/frontend."
fi

echo "Building..."
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home \
  mvn -q clean compile --no-transfer-progress

echo "Resolving classpath..."
CP=$(JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home \
  mvn -q dependency:build-classpath -Dmdep.outputFile=/dev/stdout 2>/dev/null)

echo "Starting Travel Planner A2A on http://localhost:8090"
exec $JAVA25 -cp "target/classes:$CP" nl.petereijgermans.TravelOrchestratorApp
