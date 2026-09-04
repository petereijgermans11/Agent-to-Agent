import { ChangeDetectionStrategy, Component, OnDestroy, inject } from '@angular/core';
import { WarRoomStore } from './core/war-room-store';
import { AgentPipeline } from './ui/agent-pipeline/agent-pipeline';
import { AlertConsole } from './ui/alert-console/alert-console';
import { IncidentBanner } from './ui/incident-banner/incident-banner';
import { IncidentReportPanel } from './ui/incident-report-panel/incident-report-panel';
import { WarRoomFeed } from './ui/war-room-feed/war-room-feed';

/** Shell that wires the war room store to the presentational components. */
@Component({
  selector: 'app-root',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  imports: [IncidentBanner, AlertConsole, AgentPipeline, WarRoomFeed, IncidentReportPanel],
})
export class App implements OnDestroy {
  protected readonly store = inject(WarRoomStore);

  ngOnDestroy(): void {
    this.store.stop();
  }
}
