/** The two demo alerts the operator can page the war room with. */
export interface Scenario {
  readonly id: string;
  readonly label: string;
  readonly hint: string;
  readonly alert: string;
}

const POOL_EXHAUSTED = `SEV2 alert fired at 03:14 UTC.
service: checkout-api
error_rate: 0.2% -> 46% within 90 seconds
p99_latency: 180ms -> 9400ms
recent log lines:
  WARN  HikariPool-1 - Connection is not available, request timed out after 30000ms
  ERROR checkout-api - could not obtain connection for order write
last deploy: 11 minutes ago (release 2026.9.4)`;

const CROSS_USER_LEAK = `SEV1 alert fired at 02:47 UTC.
service: account-api
symptom: customers see ANOTHER customer's name, address and last 4 card digits on /me
scope: 31 reports in 12 minutes, all during peak traffic
error_rate: flat, no exceptions logged
p99_latency: unchanged
recent log lines:
  INFO account-api - served profile user=44192 cache=HIT
  INFO account-api - served profile user=77310 cache=HIT etag=W/"44192-7"
last release: 9 days ago, no config change`;

export const SCENARIOS: readonly Scenario[] = [
  {
    id: 'pool',
    label: '🔥 Connection pool exhausted',
    hint: 'Known pattern · Triage solves it alone',
    alert: POOL_EXHAUSTED,
  },
  {
    id: 'leak',
    label: "🔓 Customers see each other's data",
    hint: 'Unknown pattern · privacy incident · escalates to Senior',
    alert: CROSS_USER_LEAK,
  },
];
