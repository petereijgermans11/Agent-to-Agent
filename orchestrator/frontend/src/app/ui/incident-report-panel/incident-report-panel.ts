import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { IncidentReport } from '../../core/incident-events';

/** Post-incident summary shown once the war room has closed the incident. */
@Component({
  selector: 'app-incident-report-panel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './incident-report-panel.html',
})
export class IncidentReportPanel {
  readonly report = input.required<IncidentReport>();
  readonly decisionClass = input.required<string>();
}
