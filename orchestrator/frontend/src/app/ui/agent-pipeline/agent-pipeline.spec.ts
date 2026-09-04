import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, expect, it, beforeEach } from 'vitest';
import { AgentPipeline } from './agent-pipeline';
import { AgentDescriptor } from '../../core/incident-events';

describe('AgentPipeline', () => {
  const agents: AgentDescriptor[] = [
    { actor: 'Monitoring', endpoint: 'http://localhost:8090', avatar: '🚨', role: 'Monitoring' },
    { actor: 'Fix:propose', endpoint: 'http://localhost:8083', avatar: '🔧', role: 'Fix · propose' },
  ];

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
  });

  it('renders one chip per agent with its current status', async () => {
    const fixture = TestBed.createComponent(AgentPipeline);
    fixture.componentRef.setInput('agents', agents);
    fixture.componentRef.setInput('statuses', { 'Fix:propose': 'running' });
    fixture.componentRef.setInput('running', true);
    await fixture.whenStable();

    const chips = fixture.nativeElement.querySelectorAll('.chip');
    expect(chips).toHaveLength(2);
    expect(chips[0].className).toContain('waiting');
    expect(chips[1].className).toContain('running');
    expect(chips[1].textContent).toContain('8083');
  });
});
