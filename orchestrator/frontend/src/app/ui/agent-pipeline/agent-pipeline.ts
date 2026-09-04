import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { AgentDescriptor, StepStatus } from '../../core/incident-events';

/** Shows every war room participant and the state it is currently in. */
@Component({
  selector: 'app-agent-pipeline',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agent-pipeline.html',
})
export class AgentPipeline {
  readonly agents = input.required<readonly AgentDescriptor[]>();
  readonly statuses = input.required<Readonly<Record<string, StepStatus>>>();
  readonly running = input.required<boolean>();

  statusOf(agent: AgentDescriptor): StepStatus {
    return this.statuses()[agent.actor] ?? 'waiting';
  }

  portOf(agent: AgentDescriptor): string {
    return agent.endpoint.split(':').pop() ?? '';
  }
}
