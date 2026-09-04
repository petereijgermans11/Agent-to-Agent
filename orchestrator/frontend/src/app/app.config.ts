import {
  ApplicationConfig,
  provideBrowserGlobalErrorListeners,
  provideZonelessChangeDetection,
} from '@angular/core';
import { WAR_ROOM_CONFIG, defaultWarRoomConfig } from './core/war-room-config';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideZonelessChangeDetection(),
    { provide: WAR_ROOM_CONFIG, useValue: defaultWarRoomConfig },
  ],
};
