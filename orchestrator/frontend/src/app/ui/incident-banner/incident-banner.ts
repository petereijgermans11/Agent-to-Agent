import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-incident-banner',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './incident-banner.html',
})
export class IncidentBanner {
  readonly live = input.required<boolean>();
  readonly elapsedLabel = input.required<string>();
}
