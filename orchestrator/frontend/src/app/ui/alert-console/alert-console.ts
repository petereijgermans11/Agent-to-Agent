import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Scenario } from '../../core/scenarios';

/** Lets the operator pick a scenario, tweak the alert payload and page the agents. */
@Component({
  selector: 'app-alert-console',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './alert-console.html',
})
export class AlertConsole {
  readonly scenarios = input.required<readonly Scenario[]>();
  readonly activeScenarioId = input.required<string>();
  readonly alert = input.required<string>();
  readonly running = input.required<boolean>();
  readonly lastActor = input<string | null>(null);

  readonly scenarioSelected = output<Scenario>();
  readonly alertChanged = output<string>();
  readonly runRequested = output<void>();

  onAlertInput(event: Event): void {
    this.alertChanged.emit((event.target as HTMLTextAreaElement).value);
  }
}
