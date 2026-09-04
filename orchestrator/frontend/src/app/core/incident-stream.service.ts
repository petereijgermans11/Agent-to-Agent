import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { IncidentEvent } from './incident-events';
import { WAR_ROOM_CONFIG } from './war-room-config';

/**
 * Bridges the orchestrator's server-sent event stream to an Observable.
 *
 * The stream is terminated explicitly on `completed` and `failed` so the browser
 * never auto-reconnects and restarts the incident.
 */
@Injectable({ providedIn: 'root' })
export class IncidentStreamService {
  private readonly config = inject(WAR_ROOM_CONFIG);

  stream(alert: string): Observable<IncidentEvent> {
    return new Observable<IncidentEvent>((subscriber) => {
      const url = `${this.config.apiBaseUrl}/api/incident/stream?alert=${encodeURIComponent(alert.trim())}`;
      const source = new EventSource(url);

      source.onmessage = (event: MessageEvent<string>) => {
        const parsed = parseEvent(event.data);
        if (!parsed) {
          return;
        }
        subscriber.next(parsed);
        if (parsed.type === 'completed') {
          subscriber.complete();
        } else if (parsed.type === 'failed') {
          subscriber.error(new Error(parsed.message));
        }
      };

      source.onerror = () => {
        // A closed connection after a terminal event is expected; anything else is a real error.
        if (source.readyState !== EventSource.CLOSED) {
          subscriber.error(new Error('Lost the connection to the war room stream.'));
        }
      };

      return () => source.close();
    });
  }
}

function parseEvent(data: string): IncidentEvent | null {
  if (!data) {
    return null;
  }
  try {
    return JSON.parse(data) as IncidentEvent;
  } catch {
    return null;
  }
}
