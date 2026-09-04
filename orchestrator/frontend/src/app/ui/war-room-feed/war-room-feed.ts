import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { FeedMessage } from '../../core/incident-events';

/** Chronological feed of what every agent said during the incident. */
@Component({
  selector: 'app-war-room-feed',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './war-room-feed.html',
})
export class WarRoomFeed {
  readonly messages = input.required<readonly FeedMessage[]>();
  readonly running = input.required<boolean>();
}
