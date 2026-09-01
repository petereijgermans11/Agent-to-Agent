import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface AgentConfig {
  name: string;
  endpoint: string;
  avatar: string;
  role: string;
}

export interface PlannerStepEvent {
  agent: string;
  endpoint: string;
  status: string;
  message: string;
  response: string;
}

export interface TravelPlanResult {
  request: string;
  research: string;
  experienceBrief: string;
  experienceEvents: string;
  experienceItinerary: string;
  guardian: string;
}

export interface PlannerDoneEvent {
  status: 'ok' | 'error';
}

export interface PlannerMessage {
  name: string;
  label: string;
  endpoint: string;
  status: string;
  body: string;
}

type PlannerStreamEvent =
  | { type: 'step'; payload: PlannerStepEvent }
  | { type: 'final'; payload: TravelPlanResult }
  | { type: 'done'; payload: PlannerDoneEvent }
  | { type: 'agent_error'; message: string };

@Injectable({ providedIn: 'root' })
export class TravelPlannerService {
  streamTravelPlan(request: string): Observable<PlannerStreamEvent> {
    return new Observable<PlannerStreamEvent>((observer) => {
      const url = `/api/travel-plan/stream?request=${encodeURIComponent(request.trim())}`;
      console.log('SSE: Opening connection to', url);
      const source = new EventSource(url);

      source.addEventListener('step', (event) => {
        console.log('SSE step event received:', event);
        const data = (event as MessageEvent<string>).data;
        console.log('SSE step data:', data);
        const parsed = this.parseJson<PlannerStepEvent>(data);
        if (parsed) {
          console.log('SSE step parsed:', parsed);
          observer.next({ type: 'step', payload: parsed });
        } else {
          console.log('SSE step parse failed:', data);
        }
      });

      source.addEventListener('final', (event) => {
        console.log('SSE final event received');
        const parsed = this.parseJson<TravelPlanResult>((event as MessageEvent<string>).data);
        if (parsed) {
          observer.next({ type: 'final', payload: parsed });
        }
      });

      source.addEventListener('done', (event) => {
        console.log('SSE done event received');
        const parsed = this.parseJson<PlannerDoneEvent>((event as MessageEvent<string>).data) ?? { status: 'ok' };
        observer.next({ type: 'done', payload: parsed });
        observer.complete();
      });

      source.addEventListener('agent_error', (event) => {
        console.log('SSE agent_error event received');
        const parsed = this.parseJson<{ message?: string }>((event as MessageEvent<string>).data);
        observer.next({ type: 'agent_error', message: parsed?.message ?? 'Stream connection failed.' });
      });

      source.addEventListener('open', () => {
        console.log('SSE connection opened');
      });

      source.onerror = (event) => {
        console.log('SSE connection error:', event);
        observer.error(new Error('SSE stream failed'));
      };

      return () => {
        console.log('SSE: Closing connection');
        source.close();
      };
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
