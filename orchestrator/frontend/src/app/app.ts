import { CommonModule } from '@angular/common';
import { Component, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  AgentConfig,
  PlannerDoneEvent,
  PlannerMessage,
  PlannerStepEvent,
  TravelPlanResult,
  TravelPlannerService,
} from './travel-planner.service';
import { Subscription } from 'rxjs';

@Component({
  imports: [CommonModule, FormsModule],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App implements OnDestroy {
  readonly agents: AgentConfig[] = [
    { name: 'TravelResearch', endpoint: 'http://localhost:8082', avatar: '🗺️', role: 'Researcher' },
    { name: 'TravelExperience:brief', endpoint: 'http://localhost:8083', avatar: '🧭', role: 'Experience Curator' },
    { name: 'TravelExperience:events', endpoint: 'http://localhost:8083', avatar: '🎭', role: 'Experience Curator' },
    { name: 'TravelExperience:itinerary', endpoint: 'http://localhost:8083', avatar: '📅', role: 'Experience Curator' },
    { name: 'TravelGuardian', endpoint: 'http://localhost:8084', avatar: '🛡️', role: 'Budget Guardian' },
    { name: 'TravelNegotiation', endpoint: 'http://localhost:8083', avatar: '🤝', role: 'Negotiation' },
    { name: 'TravelNegotiation:guardian', endpoint: 'http://localhost:8084', avatar: '🛡️', role: 'Guardian asks' },
    { name: 'TravelNegotiation:curator', endpoint: 'http://localhost:8083', avatar: '🎭', role: 'Curator replies' },
    { name: 'TravelNegotiation:approved', endpoint: 'http://localhost:8084', avatar: '✅', role: 'Agreement' },
  ];

  request = 'Plan a 4-day New York conference trip in September, budget 1900 EUR, with a food event and live music evening and cinema.';
  running = false;
  statuses: Record<string, string> = this.initialStatuses();
  messages: PlannerMessage[] = [];
  finalResult: TravelPlanResult | null = null;
  private lastAgent: string | null = null;
  private streamSubscription: Subscription | null = null;

  constructor(
    private readonly travelPlannerService: TravelPlannerService,
    private readonly cdr: ChangeDetectorRef,
  ) {}

  ngOnDestroy(): void {
    this.streamSubscription?.unsubscribe();
  }

  runWorkflow(): void {
    this.streamSubscription?.unsubscribe();
    this.running = true;
    this.statuses = this.initialStatuses();
    this.messages = [];
    this.finalResult = null;
    this.lastAgent = null;
    this.cdr.markForCheck();

    this.streamSubscription = this.travelPlannerService.streamTravelPlan(this.request).subscribe({
      next: (event) => {
        console.log('Event received:', event);
        if (event.type === 'step') {
          this.applyStep(event.payload);
          this.cdr.markForCheck();
          return;
        }
        if (event.type === 'final') {
          this.finalResult = event.payload;
          console.log('Final result set:', this.finalResult);
          this.cdr.markForCheck();
          return;
        }
        if (event.type === 'done') {
          this.applyDone(event.payload);
          this.running = false;
          console.log('Workflow complete');
          this.cdr.markForCheck();
          return;
        }
        this.applyAgentError(event.message);
        this.cdr.markForCheck();
      },
      error: (err) => {
        console.error('Stream error:', err);
        this.running = false;
        this.cdr.markForCheck();
      },
      complete: () => {
        console.log('Stream completed');
        this.running = false;
        this.cdr.markForCheck();
      },
    });
  }

  trackByAgent(_: number, agent: AgentConfig): string {
    return agent.name;
  }

  private initialStatuses(): Record<string, string> {
    return Object.fromEntries(this.agents.map((agent) => [agent.name, 'waiting']));
  }

  private applyStep(payload: PlannerStepEvent): void {
    console.log('applyStep called with:', payload);
    this.lastAgent = payload.agent;
    this.statuses = { ...this.statuses, [payload.agent]: payload.status };
    this.upsertMessage({
      name: payload.agent,
      label: this.resolveLabel(payload.agent),
      endpoint: this.resolveEndpoint(payload.agent),
      status: payload.status,
      body: payload.response || payload.message || 'Working...',
    });
    console.log('Messages after applyStep:', this.messages);
  }

  private applyDone(payload: PlannerDoneEvent): void {
    if (payload.status === 'error' && this.lastAgent) {
      this.statuses = { ...this.statuses, [this.lastAgent]: 'needs_review' };
    }
  }

  private applyAgentError(message: string): void {
    if (!this.lastAgent) {
      return;
    }
    this.statuses = { ...this.statuses, [this.lastAgent]: 'needs_review' };
    this.upsertMessage({
      name: this.lastAgent,
      label: this.resolveLabel(this.lastAgent),
      endpoint: this.resolveEndpoint(this.lastAgent),
      status: 'needs_review',
      body: message,
    });
  }

  private resolveLabel(agentName: string): string {
    const agent = this.agents.find((item) => item.name === agentName);
    if (!agent) {
      return `🤖 ${agentName}`;
    }
    return `${agent.avatar} ${agent.role}`;
  }

  private resolveEndpoint(agentName: string): string {
    const agent = this.agents.find((item) => item.name === agentName);
    return agent?.endpoint ?? '';
  }

  private upsertMessage(message: PlannerMessage): void {
    console.log('upsertMessage called with:', message);
    const index = this.messages.findIndex((item) => item.name === message.name);
    if (index < 0) {
      this.messages = [...this.messages, message];
      console.log('Message added (new):', this.messages);
      return;
    }
    const next = [...this.messages];
    next[index] = message;
    this.messages = next;
    console.log('Message updated (existing):', this.messages);
  }
}
