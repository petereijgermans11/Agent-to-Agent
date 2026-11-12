import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface AgentConfig {
  name: string;
  endpoint: string;
  avatar: string;
  role: string;
}

export interface WarRoomStepEvent {
  agent: string;
  endpoint: string;
  status: string;
  message: string;
  response: string;
}

export interface IncidentReport {
  alert: string;
  triageAnalysis: string;
  rootCause: string;
  escalated: boolean;
  remediationOptions: string;
  decision: string;
  decisionReason: string;
  statusPage: string;
  actionLog: string;
}

export interface WarRoomDoneEvent {
  status: 'ok' | 'error';
}

export interface WarRoomMessage {
  name: string;
  label: string;
  endpoint: string;
  status: string;
  body: string;
}

export type WarRoomStreamEvent =
  | { type: 'step'; payload: WarRoomStepEvent }
  | { type: 'final'; payload: IncidentReport }
  | { type: 'done'; payload: WarRoomDoneEvent }
  | { type: 'agent_error'; message: string };

@Injectable({ providedIn: 'root' })
export class IncidentService {
  streamIncident(alert: string): Observable<WarRoomStreamEvent> {
    return new Observable<WarRoomStreamEvent>((observer) => {
      const url = `/api/incident/stream?alert=${encodeURIComponent(alert.trim())}`;
      const source = new EventSource(url);

      source.addEventListener('step', (event) => {
        const parsed = this.parseJson<WarRoomStepEvent>((event as MessageEvent<string>).data);
        if (parsed) {
          observer.next({ type: 'step', payload: parsed });
        }
      });

      source.addEventListener('final', (event) => {
        const parsed = this.parseJson<IncidentReport>((event as MessageEvent<string>).data);
        if (parsed) {
          observer.next({ type: 'final', payload: parsed });
        }
      });

      source.addEventListener('done', (event) => {
        const parsed = this.parseJson<WarRoomDoneEvent>((event as MessageEvent<string>).data) ?? { status: 'ok' };
        observer.next({ type: 'done', payload: parsed });
        observer.complete();
      });

      source.addEventListener('agent_error', (event) => {
        const parsed = this.parseJson<{ message?: string }>((event as MessageEvent<string>).data);
        observer.next({ type: 'agent_error', message: parsed?.message ?? 'Stream connection failed.' });
      });

      source.onerror = () => {
        observer.error(new Error('SSE stream failed'));
      };

      return () => source.close();
    });
  }

  private parseJson<T>(value: string): T | null {
    if (!value) {
      return null;
    }
    try {
      return JSON.parse(value) as T;
    } catch {
      return null;
    }
  }
}
