import { InjectionToken } from '@angular/core';

/** Runtime configuration of the war room UI. */
export interface WarRoomConfig {
  /** Base URL of the orchestrator API. Empty means "same origin". */
  readonly apiBaseUrl: string;
  /** A2A endpoints, shown next to each agent so the demo stays explainable. */
  readonly endpoints: {
    readonly warRoom: string;
    readonly triage: string;
    readonly fix: string;
    readonly comms: string;
    readonly senior: string;
  };
}

export const WAR_ROOM_CONFIG = new InjectionToken<WarRoomConfig>('WAR_ROOM_CONFIG');

export const defaultWarRoomConfig: WarRoomConfig = {
  apiBaseUrl: '',
  endpoints: {
    warRoom: 'http://localhost:8090',
    triage: 'http://localhost:8082',
    fix: 'http://localhost:8083',
    comms: 'http://localhost:8084',
    senior: 'http://localhost:8085',
  },
};
