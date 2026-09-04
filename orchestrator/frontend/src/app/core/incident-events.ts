/** Wire contract with `nl.petereijgermans.warroom.domain.IncidentEvent`. */

export type StepStatus =
  | 'waiting'
  | 'discovering'
  | 'running'
  | 'done'
  | 'escalated'
  | 'agreed'
  | 'needs_review';

export type RemediationChoice = 'ROLLBACK' | 'HOTFIX';

export interface IncidentReport {
  readonly alert: string;
  readonly triageAnalysis: string;
  readonly rootCause: string;
  readonly escalated: boolean;
  readonly remediationOptions: string;
  readonly decision: RemediationChoice;
  readonly decisionReason: string;
  readonly statusPage: string;
  readonly actionLog: string;
}

export interface StepEvent {
  readonly type: 'step';
  readonly actor: string;
  readonly endpoint: string;
  readonly status: StepStatus;
  readonly message: string;
  readonly response: string;
}

export interface ReportEvent {
  readonly type: 'report';
  readonly report: IncidentReport;
}

export interface CompletedEvent {
  readonly type: 'completed';
  readonly elapsedSeconds: number;
}

export interface FailedEvent {
  readonly type: 'failed';
  readonly message: string;
}

export type IncidentEvent = StepEvent | ReportEvent | CompletedEvent | FailedEvent;

/** A single card on the live war room feed. */
export interface FeedMessage {
  readonly actor: string;
  readonly label: string;
  readonly endpoint: string;
  readonly status: StepStatus;
  readonly body: string;
}

/** One participant of the war room, as shown in the pipeline. */
export interface AgentDescriptor {
  readonly actor: string;
  readonly endpoint: string;
  readonly avatar: string;
  readonly role: string;
}
