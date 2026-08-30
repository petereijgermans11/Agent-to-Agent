# A2A (Agent-to-Agent) Communication Demo Project

This repo has two A2A demos:

1. **Core A2A orchestration** — `baavenger` delegates between `ironram` and `bruce-baaner`
2. **Travel Planner A2A** — `baavenger` runs a web UI and orchestrates `travel-research`, `travel-experience`, and `travel-guardian`

---

## Project structure

| Directory | Role | Port |
|-----------|------|------|
| `ironram/` | Quarkus A2A server — IronRam | 8080 |
| `bruce-baaner/` | Quarkus A2A server — Bruce Baaner | 8081 |
| `travel-research/` | Travel research + flights + hotels | 8082 |
| `travel-experience/` | Events + itinerary builder | 8083 |
| `travel-guardian/` | Budget validator | 8084 |
| `baavenger/` | Orchestrator client + Travel Planner UI | 8090 |

---

## Prerequisites

| Tool | Version |
|------|---------|
| Java (Temurin) | 25 |
| Maven | 3.8+ |
| Ollama | latest |

---

## 1. Start Ollama

```bash
ollama serve
ollama pull granite4:latest
```

Verify:
```bash
curl http://localhost:11434/api/tags
```

---

## 2. Start the A2A servers

### Core demo

```bash
cd ironram
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home ./mvnw quarkus:dev
```

```bash
cd bruce-baaner
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home ./mvnw quarkus:dev -Dquarkus.http.port=8081
```

### Travel Planner A2A

```bash
cd /Users/petereijgermans/Desktop/Agent-to-Agent
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-research quarkus:dev
```

```bash
cd /Users/petereijgermans/Desktop/Agent-to-Agent
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-experience quarkus:dev
```

```bash
cd /Users/petereijgermans/Desktop/Agent-to-Agent
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn -pl travel-guardian quarkus:dev
```

Wait for:
- `Listening on: http://localhost:8080`
- `Listening on: http://localhost:8081`
- `Listening on: http://localhost:8082`
- `Listening on: http://localhost:8083`
- `Listening on: http://localhost:8084`

---

## 3. Run the demos

### Core A2A orchestration

```bash
cd baavenger
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home mvn clean compile exec:java
```

Expected output includes fetching the agent cards from 8080 and 8081, then the final mission result.

### Travel Planner A2A UI

```bash
cd baavenger
bash start-travel-planner.sh
```

Then open:

```text
http://localhost:8090
```

The UI shows the live A2A chain:

```text
TravelResearch (8082) → TravelExperience (8083) → TravelGuardian (8084)
```

`TravelExperience` is split into substeps in the UI:

```text
TravelExperience:brief → TravelExperience:events → TravelExperience:itinerary
```

If a substep fails or returns empty model output, the UI marks it as `needs_review` instead of staying on `Working...`.

---

## Travel Planner flow

Enter a request like:

> Plan a 4-day New York conference trip in September, budget 1900 EUR, with a food event and live music evening and cinema.

The orchestrator fetches the agent cards, sends the request to `travel-research`, passes the result to `travel-experience`, and then validates it in `travel-guardian`.

---

## Production build

```bash
./mvnw package -Dquarkus.package.jar.type=uber-jar
```

Native build:

```bash
./mvnw package -Dnative
```
