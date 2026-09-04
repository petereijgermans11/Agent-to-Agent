import { Injectable, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import {
  AgentDescriptor,
  FeedMessage,
  IncidentEvent,
  IncidentReport,
  StepEvent,
  StepStatus,
} from './incident-events';
import { IncidentStreamService } from './incident-stream.service';
import { SCENARIOS, Scenario } from './scenarios';
import { WAR_ROOM_CONFIG } from './war-room-config';

/**
 * Single source of truth for the war room screen.
 *
 * All state is exposed as signals, so the app runs zoneless and no component has
 * to trigger change detection by hand.
 */
@Injectable({ providedIn: 'root' })
export class WarRoomStore {
  private readonly stream = inject(IncidentStreamService);
  private readonly config = inject(WAR_ROOM_CONFIG);

  readonly scenarios = SCENARIOS;
  readonly agents: readonly AgentDescriptor[] = buildAgents(this.config.endpoints);

  private readonly activeScenarioIdState = signal<string>(SCENARIOS[0].id);
  private readonly alertState = signal<string>(SCENARIOS[0].alert);
  private readonly runningState = signal(false);
  private readonly statusesState = signal<Readonly<Record<string, StepStatus>>>(this.initialStatuses());
  private readonly messagesState = signal<readonly FeedMessage[]>([]);
  private readonly reportState = signal<IncidentReport | null>(null);
  private readonly lastActorState = signal<string | null>(null);
  private readonly elapsedSecondsState = signal(0);

  readonly activeScenarioId = this.activeScenarioIdState.asReadonly();
  readonly alert = this.alertState.asReadonly();
  readonly running = this.runningState.asReadonly();
  readonly statuses = this.statusesState.asReadonly();
  readonly messages = this.messagesState.asReadonly();
  readonly report = this.reportState.asReadonly();
  readonly lastActor = this.lastActorState.asReadonly();

  readonly elapsedLabel = computed(() => {
    const total = this.elapsedSecondsState();
    const minutes = Math.floor(total / 60);
    const seconds = total % 60;
    return `${pad(minutes)}:${pad(seconds)}`;
  });

  readonly decisionClass = computed(() => {
    const report = this.reportState();
    if (!report) {
      return '';
    }
    return report.decision === 'ROLLBACK' ? 'decision-rollback' : 'decision-hotfix';
  });

  private subscription: Subscription | null = null;
  private timer: ReturnType<typeof setInterval> | null = null;

  selectScenario(scenario: Scenario): void {
    if (this.runningState()) {
      return;
    }
    this.activeScenarioIdState.set(scenario.id);
    this.alertState.set(scenario.alert);
  }

  updateAlert(alert: string): void {
    this.alertState.set(alert);
  }

  run(): void {
    this.subscription?.unsubscribe();
    this.reset();
    this.startTimer();

    this.subscription = this.stream.stream(this.alertState()).subscribe({
      next: (event) => this.apply(event),
      error: (error: Error) => {
        this.flagLastActor(error.message);
        this.finish();
      },
      complete: () => this.finish(),
    });
  }

  stop(): void {
    this.subscription?.unsubscribe();
    this.subscription = null;
    this.stopTimer();
  }

  private apply(event: IncidentEvent): void {
    switch (event.type) {
      case 'step':
        this.applyStep(event);
        break;
      case 'report':
        this.reportState.set(event.report);
        break;
      case 'completed':
        this.elapsedSecondsState.set(event.elapsedSeconds);
        break;
      case 'failed':
        this.flagLastActor(event.message);
        break;
    }
  }

  private applyStep(step: StepEvent): void {
    this.lastActorState.set(step.actor);
    this.statusesState.update((statuses) => ({ ...statuses, [step.actor]: step.status }));
    this.upsertMessage({
      actor: step.actor,
      label: this.labelFor(step.actor),
      endpoint: step.endpoint || this.endpointFor(step.actor),
      status: step.status,
      body: step.response || step.message || 'Working...',
    });
  }

  private flagLastActor(message: string): void {
    const actor = this.lastActorState();
    if (!actor) {
      return;
    }
    this.statusesState.update((statuses) => ({ ...statuses, [actor]: 'needs_review' }));
    this.upsertMessage({
      actor,
      label: this.labelFor(actor),
      endpoint: this.endpointFor(actor),
      status: 'needs_review',
      body: message,
    });
  }

  private upsertMessage(message: FeedMessage): void {
    this.messagesState.update((messages) => {
      const index = messages.findIndex((item) => item.actor === message.actor);
      if (index < 0) {
        return [...messages, message];
      }
      return messages.map((item, position) => (position === index ? message : item));
    });
  }

  private labelFor(actor: string): string {
    const agent = this.agents.find((item) => item.actor === actor);
    return agent ? `${agent.avatar} ${agent.role}` : `🤖 ${actor}`;
  }

  private endpointFor(actor: string): string {
    return this.agents.find((item) => item.actor === actor)?.endpoint ?? '';
  }

  private reset(): void {
    this.runningState.set(true);
    this.statusesState.set(this.initialStatuses());
    this.messagesState.set([]);
    this.reportState.set(null);
    this.lastActorState.set(null);
  }

  private finish(): void {
    this.runningState.set(false);
    this.stopTimer();
  }

  private startTimer(): void {
    this.stopTimer();
    this.elapsedSecondsState.set(0);
    this.timer = setInterval(() => this.elapsedSecondsState.update((seconds) => seconds + 1), 1000);
  }

  private stopTimer(): void {
    if (this.timer !== null) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  private initialStatuses(): Record<string, StepStatus> {
    return Object.fromEntries(this.agents.map((agent) => [agent.actor, 'waiting' as StepStatus]));
  }
}

function buildAgents(endpoints: {
  warRoom: string;
  triage: string;
  fix: string;
  comms: string;
  senior: string;
}): readonly AgentDescriptor[] {
  return [
    { actor: 'Monitoring', endpoint: endpoints.warRoom, avatar: '🚨', role: 'Monitoring' },
    { actor: 'Triage:analyze_logs', endpoint: endpoints.triage, avatar: '🕵️', role: 'Triage · analyze_logs' },
    { actor: 'Triage:correlate', endpoint: endpoints.triage, avatar: '🔗', role: 'Triage · correlate' },
    { actor: 'Triage:escalate', endpoint: endpoints.triage, avatar: '📡', role: 'Triage · escalate' },
    { actor: 'Senior:deep_debug', endpoint: endpoints.senior, avatar: '🧑‍💻', role: 'Senior · deep_debug' },
    { actor: 'Fix:propose', endpoint: endpoints.fix, avatar: '🔧', role: 'Fix · propose' },
    { actor: 'Negotiation:comms', endpoint: endpoints.comms, avatar: '📣', role: 'Comms pushback' },
    { actor: 'Negotiation:fix', endpoint: endpoints.fix, avatar: '🔧', role: 'Fix counter' },
    { actor: 'Negotiation:agreed', endpoint: endpoints.warRoom, avatar: '🤝', role: 'Agreement' },
    { actor: 'Comms:statuspage', endpoint: endpoints.comms, avatar: '📰', role: 'Status page' },
    { actor: 'Resolved', endpoint: endpoints.warRoom, avatar: '🏁', role: 'Resolved' },
  ];
}

function pad(value: number): string {
  return value.toString().padStart(2, '0');
}
