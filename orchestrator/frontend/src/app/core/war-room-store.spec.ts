import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest';
import { WarRoomStore } from './war-room-store';
import { IncidentStreamService } from './incident-stream.service';
import { IncidentEvent } from './incident-events';
import { WAR_ROOM_CONFIG, defaultWarRoomConfig } from './war-room-config';
import { Observable, Subject } from 'rxjs';

describe('WarRoomStore', () => {
  let events: Subject<IncidentEvent>;
  let store: WarRoomStore;

  beforeEach(() => {
    vi.useFakeTimers();
    events = new Subject<IncidentEvent>();

    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: WAR_ROOM_CONFIG, useValue: defaultWarRoomConfig },
        {
          provide: IncidentStreamService,
          useValue: { stream: () => events.asObservable() as Observable<IncidentEvent> },
        },
      ],
    });
    store = TestBed.inject(WarRoomStore);
  });

  afterEach(() => {
    store.stop();
    vi.useRealTimers();
  });

  it('starts with every agent waiting and no report', () => {
    expect(store.running()).toBe(false);
    expect(store.report()).toBeNull();
    expect(Object.values(store.statuses()).every((status) => status === 'waiting')).toBe(true);
  });

  it('switches the alert payload when another scenario is picked', () => {
    store.selectScenario(store.scenarios[1]);

    expect(store.activeScenarioId()).toBe('leak');
    expect(store.alert()).toContain('account-api');
  });

  it('refuses to switch scenario while a run is in progress', () => {
    store.run();
    store.selectScenario(store.scenarios[1]);

    expect(store.activeScenarioId()).toBe('pool');
  });

  it('projects step events onto statuses and the feed', () => {
    store.run();

    events.next({
      type: 'step',
      actor: 'Triage:analyze_logs',
      endpoint: 'http://localhost:8082',
      status: 'running',
      message: 'Reading logs...',
      response: '',
    });

    expect(store.statuses()['Triage:analyze_logs']).toBe('running');
    expect(store.messages()).toHaveLength(1);
    expect(store.messages()[0].body).toBe('Reading logs...');
    expect(store.lastActor()).toBe('Triage:analyze_logs');
  });

  it('replaces the feed card of an agent instead of appending a duplicate', () => {
    store.run();
    const step = {
      type: 'step',
      actor: 'Triage:analyze_logs',
      endpoint: 'http://localhost:8082',
      status: 'running',
      message: 'Reading logs...',
      response: '',
    } as const;

    events.next(step);
    events.next({ ...step, status: 'done', response: 'root cause found' });

    expect(store.messages()).toHaveLength(1);
    expect(store.messages()[0].status).toBe('done');
    expect(store.messages()[0].body).toBe('root cause found');
  });

  it('stores the report and stops running when the stream completes', () => {
    store.run();
    expect(store.running()).toBe(true);

    events.next({
      type: 'report',
      report: {
        alert: 'a',
        triageAnalysis: 'b',
        rootCause: 'c',
        escalated: false,
        remediationOptions: 'd',
        decision: 'ROLLBACK',
        decisionReason: 'e',
        statusPage: 'f',
        actionLog: 'g',
      },
    });
    events.next({ type: 'completed', elapsedSeconds: 42 });
    events.complete();

    expect(store.report()?.decision).toBe('ROLLBACK');
    expect(store.decisionClass()).toBe('decision-rollback');
    expect(store.elapsedLabel()).toBe('00:42');
    expect(store.running()).toBe(false);
  });

  it('flags the last agent for review when the stream fails', () => {
    store.run();
    events.next({
      type: 'step',
      actor: 'Fix:propose',
      endpoint: 'http://localhost:8083',
      status: 'running',
      message: 'Weighing options...',
      response: '',
    });
    events.error(new Error('Lost the connection to the war room stream.'));

    expect(store.statuses()['Fix:propose']).toBe('needs_review');
    expect(store.messages()[0].body).toContain('Lost the connection');
    expect(store.running()).toBe(false);
  });

  it('ticks the elapsed timer once per second while running', () => {
    store.run();

    vi.advanceTimersByTime(65_000);

    expect(store.elapsedLabel()).toBe('01:05');
  });
});
