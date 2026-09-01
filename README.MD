# Travel Planner A2A

This repository now contains a single A2A setup for travel planning:

- `travel-research` (port `8082`)
- `travel-experience` (port `8083`)
- `travel-guardian` (port `8084`)
- `orchestrator` (UI + orchestration on `8090`)

The orchestrator UI is built with **Angular 21** using:
- components (`src/app/app.ts` + `app.html` + `app.css`)
- service (`src/app/travel-planner.service.ts`) for SSE communication

## Prerequisites

- Java 25
- Maven 3.8+
- Ollama
- Node.js `>= 22.12.0` (for Angular 21 builds)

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

Build Angular frontend (from `orchestrator/frontend`):

```bash
cd orchestrator/frontend
npm run build:orchestrator
```

Then start orchestrator:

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

Agent personas in the UI:

- 🗺️ **Researcher** (`TravelResearch`)
- 🧭/🎭/📅 **Experience Curator** (`TravelExperience` substeps)
- 🛡️ **Budget Guardian** (`TravelGuardian`)

If Guardian detects budget pressure (`NEEDS REVIEW`), the orchestrator triggers a visible **TravelNegotiation** step (`🤝`) where Guardian requests a cheaper alternative from Experience Curator before final validation.
