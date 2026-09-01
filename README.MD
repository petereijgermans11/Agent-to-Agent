# Travel Planner A2A

This repository now contains a single A2A setup for travel planning:

- `travel-research` (port `8082`)
- `travel-experience` (port `8083`)
- `travel-guardian` (port `8084`)
- `orchestrator` (UI + orchestration on `8090`)

## Prerequisites

- Java 25
- Maven 3.8+
- Ollama

## 1. Start Ollama

```bash
ollama serve
ollama pull granite4:latest
```

Check:

```bash
curl http://localhost:11434/api/tags
```

## 2. Start A2A agents

From repo root, run each in a separate terminal:

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-research quarkus:dev
```

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-experience quarkus:dev
```

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-guardian quarkus:dev
```

## 3. Start orchestrator

```bash
cd orchestrator
bash start-travel-planner.sh
```

Open:

```text
http://localhost:8090
```

The live flow is:

```text
TravelResearch (8082) → TravelExperience (8083) → TravelGuardian (8084)
```

`TravelExperience` is shown as:

```text
TravelExperience:brief → TravelExperience:events → TravelExperience:itinerary
```
