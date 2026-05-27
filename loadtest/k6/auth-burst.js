import http from 'k6/http';
import { check, sleep } from 'k6';

// Auth burst: 500 RPS for 2 minutes against /api/auth/login.
// Baseline target: p95 < 400 ms, error_rate < 0.1%.
export const options = {
  scenarios: {
    burst: {
      executor: 'constant-arrival-rate',
      rate: 500, timeUnit: '1s',
      duration: '2m',
      preAllocatedVUs: 50, maxVUs: 200,
    },
  },
  thresholds: {
    http_req_failed:    ['rate<0.001'],
    http_req_duration:  ['p(95)<400'],
  },
};

const BASE = __ENV.GATEWAY_URL || 'http://localhost:18080';

export default function () {
  const res = http.post(`${BASE}/api/auth/login`, JSON.stringify({
    email: 'load@acme.test', password: 'load-password'
  }), { headers: { 'Content-Type': 'application/json' } });
  check(res, { 'status is 200 or 401': r => r.status === 200 || r.status === 401 });
  sleep(0.1);
}
