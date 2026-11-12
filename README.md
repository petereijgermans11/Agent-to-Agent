# 🚨 Production Incident War Room (A2A)

A live multi-agent incident response demo built on the A2A (Agent-to-Agent) protocol.
Production is on fire, an alert fires, and five agents must collaborate under time pressure.

| Agent | Module | Port | Capabilities |
|---|---|---|---|
| 🚨 Monitoring | `orchestrator` (local) | 8090 | detect, alert |
| 🕵️ Triage | `incident-triage` | 8082 | `analyze_logs`, `correlate` |
| 🔧 Fix | `incident-fix` | 8083 | `propose_fix`, `propose_rollback` |
| 📣 Comms | `incident-comms` | 8084 | `notify` |
| 🧑‍💻 Senior engineer | `incident-senior` | 8085 | `deep_debug` |

## Modules

| Module | Purpose |
|---|---|
| `incident-a2a-support` | Shared A2A building blocks: `SkillAgentExecutor`, `AgentCards`, `A2aMessages`, `IncidentMarkers`, `AgentIdentityConfig` |
| `incident-triage` / `incident-fix` / `incident-comms` / `incident-senior` | Quarkus + LangChain4j A2A agent servers |
| `orchestrator` | Quarkus service that drives the war room, exposes the SSE API and serves the Angular UI |

## Architecture

The orchestrator is layered, with no orchestration logic in the transport layer:

```
IncidentStreamResource (REST/SSE)
        └── WarRoomOrchestrator          sequencing only
                └── *Stage beans         TriageStage, EscalationStage, RemediationStage,
                    │                    NegotiationStage, StatusPageStage
                    └── *Port interfaces TriagePort, SeniorEngineerPort,
                        │                RemediationPort, CommunicationPort
                        └── A2a*Adapter  LangChain4j A2A client implementations
```

Supporting pieces: `WarRoomTimeline` + `IncidentEventSink` decouple narration from SSE,
`EndpointDirectory` maps an `Actor` to its URL, `AgentCalls.withFallback(...)` wraps every
remote call in a timeout plus a deterministic fallback, and `DecisionPolicy` /
`PatternClassifier` hold the pure decision rules (unit tested without Quarkus).

The SSE payload is a sealed `IncidentEvent` hierarchy with a Jackson `type` discriminator
(`step`, `report`, `completed`, `failed`), mirrored in `frontend/src/app/core/incident-events.ts`.

## Flow

1. **Alert** — Monitoring agent opens the incident from the alert payload.
2. **Live triage** — Triage agent streams `analyze_logs` and `correlate` findings over **SSE**.
3. **Escalation (fallback)** — if the pattern does not fit Triage's capabilities
   (`pattern: unknown`, `confidence: low`, or no known keyword), the case is delegated
   to the Senior engineer agent (`deep_debug`).
4. **Negotiation** — Fix agent proposes `[ROLLBACK]` vs `[HOTFIX]`; Comms agent pushes back on
   customer impact. Both state a `POSITION:`. If they disagree, a deterministic tie-break decides:
   hotfix ETA > `warroom.downtime-budget-minutes` → ROLLBACK, otherwise HOTFIX.
5. **Resolve** — Comms agent publishes the status page; the incident report artifact contains
   root cause, remediation options, decision + reason, status page and action log.

Two built-in scenarios in the UI:

- **🔥 Connection pool exhausted** — known pattern, Triage resolves it alone.
- **🔓 Customers see each other's data** — unknown pattern (cross-customer cache leak), escalates to the Senior engineer.
---

## the overall flow


```text
                         ┌─────────────────┐
                         │    Angular UI   │
                         └────────┬────────┘
                                  │ SSE
                                  ▼
                    ┌─────────────────────────┐
                    │ IncidentStreamResource  │
                    └────────────┬────────────┘
                                 │
                                 ▼
                    ┌─────────────────────────┐
                    │   WarRoomOrchestrator   │
                    └────────────┬────────────┘
                                 │
             ┌───────────────────┼───────────────────┐
             │                   │                   │
             ▼                   ▼                   ▼
        TriageStage        EscalationStage      RemediationStage
             │                   │                   │
        TriagePort         SeniorPort          RemediationPort
             │                   │                   │
        A2A Adapter         A2A Adapter          A2A Adapter
             │                   │                   │
             ▼                   ▼                   ▼
        Triage Agent        Senior Agent          Fix Agent
             │                   │                   │
             └───────────┬───────┴───────────────────┘
                         │
                         ▼
                  NegotiationStage
                    /          \
                   ▼            ▼
              Fix Agent     Comms Agent
                   \            /
                    ▼          ▼
                      Decision
                         │
                         ▼
                  StatusPageStage
                         │
                         ▼
                    Comms Agent
                         │
                         ▼
                     RESOLVED
```

## UI

Angular 22 in `orchestrator/frontend`, built straight into
`orchestrator/src/main/resources/META-INF/resources` so Quarkus serves it.

- `src/app/core/` — `WarRoomStore` (signal-based single source of truth),
  `IncidentStreamService` (SSE), `WAR_ROOM_CONFIG` injection token, scenarios, event types
- `src/app/ui/` — `incident-banner`, `alert-console`, `agent-pipeline`, `war-room-feed`,
  `incident-report-panel`
- Zoneless change detection, signal `input()` / `output()`, `@if` / `@for` control flow,
  `strict` + `strictTemplates`, one shared design system in `src/styles.css`
- Tests run on Vitest (`npm test`), linting via `angular-eslint` (`npm run lint`)

## Prerequisites

- Java 25 (`JAVA_HOME` must point at a JDK 25)
- Ollama
- Node.js `^22.22.3 || ^24.15.0 || ^26.0.0` (Angular 22 !)

Maven itself is not required — use the bundled wrapper `./mvnw`.

## 1. Start Ollama

```bash
ollama serve
ollama pull granite4:latest
```

Check:

```bash
curl http://localhost:11434/api/tags
```

## 2. Build everything

```bash
./mvnw clean install
```

To rebuild the Angular bundle:

```bash
npm --prefix orchestrator/frontend ci
npm --prefix orchestrator/frontend run build
```

## 3. Start the A2A agents

From the repo root, each in its own terminal:

```bash
./mvnw -pl incident-triage quarkus:dev
./mvnw -pl incident-fix    quarkus:dev
./mvnw -pl incident-comms  quarkus:dev
./mvnw -pl incident-senior quarkus:dev
```

Running several dev modes at once means only the first can bind the debug port, so add
`-Ddebug=false` to the others (or give each its own `-Ddebug=<port>`).

Verify the agent cards:

```bash
for p in 8082 8083 8084 8085; do curl -s http://localhost:$p/.well-known/agent-card.json | head -c 200; echo; done
```

## 4. Start the war room

```bash
./mvnw -pl orchestrator quarkus:dev -Ddebug=false
```

Open <http://localhost:8090>, pick a scenario and press **▶ Page the agents**.

For front-end development run Angular separately; `proxy.conf.json` forwards `/api` to 8090:

```bash
npm --prefix orchestrator/frontend start   # http://localhost:4200
```

## 5. Test without the UI

```bash
curl -sN -H 'Accept: text/event-stream' \
  "http://localhost:8090/api/incident/stream?alert=SEV2%20checkout-api%20HikariPool-1%20connection%20timeout%20after%20deploy"
```

Expected event sequence: `Monitoring` → `Triage:analyze_logs` → `Triage:correlate`
→ (optional `Triage:escalate` → `Senior:deep_debug`) → `Fix:propose`
→ `Negotiation:comms` → `Negotiation:fix` → `Negotiation:agreed`
→ `Comms:statuspage` → `Resolved`, followed by a `report` and a `completed` event.

## Configuration

Orchestrator (`orchestrator/src/main/resources/application.properties`):

| Key | Default | Meaning |
|---|---|---|
| `quarkus.http.port` | `8090` | War room port |
| `warroom.agent-timeout` | `45s` | Per-call A2A timeout before the fallback kicks in |
| `warroom.downtime-budget-minutes` | `5` | Tie-break threshold for ROLLBACK vs HOTFIX |
| `warroom.agents.triage/fix/comms/senior` | `http://localhost:808x` | A2A endpoints |

Agents (`incident-*/src/main/resources/application.properties`):

| Key | Meaning |
|---|---|
| `incident.agent.url` / `incident.agent.version` | Identity advertised on the agent card |
| `quarkus.langchain4j.ollama.*` | Model, base URL, temperature, timeout |

## Notes

- Every A2A call is wrapped in a timeout with a deterministic fallback, so the demo never
  stalls when the local model is slow or returns an empty response.
- Fix and Comms each expose one A2A endpoint but two behaviours, selected by markers in the
  payload (`[COMMS_PUSHBACK]`, `[STATUS_PAGE]`, `[DECISION]`, `[TRIAGE_FINDINGS]`) — all
  defined once in `IncidentMarkers`.
- The Fix and Comms system prompts have opposing objectives (minimise downtime vs avoid visible
  feature loss), which produces genuine disagreement without scripting.
- `langchain4j-agentic` is compiled against a newer `langchain4j-core` than the Quarkus BOM
  manages; the orchestrator pins the newer core in its own `dependencyManagement`.
- The A2A SDK dispatches executions on its own thread pool, so `SkillAgentExecutor` activates a
  CDI request context around the skill — LangChain4j AI services are request scoped.
