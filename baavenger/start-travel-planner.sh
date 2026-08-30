#!/usr/bin/env bash
set -euo pipefail

JAVA25=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home/bin/java
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

echo "Building..."
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home \
  mvn -q clean compile --no-transfer-progress

echo "Resolving classpath..."
CP=$(JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home \
  mvn -q dependency:build-classpath -Dmdep.outputFile=/dev/stdout 2>/dev/null)

echo "Starting Travel Planner A2A on http://localhost:8090"
exec $JAVA25 -cp "target/classes:$CP" nl.petereijgermans.TravelOrchestratorApp
