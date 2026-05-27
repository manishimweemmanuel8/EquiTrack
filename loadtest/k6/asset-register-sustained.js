import http from 'k6/http';
import { check } from 'k6';

// Sustained asset registration: 100 RPS for 10 minutes.
// Baseline: p95 < 500 ms, error_rate < 0.5%.
export const options = {
  scenarios: {
    sustained: {
      executor: 'constant-arrival-rate',
      rate: 100, timeUnit: '1s',
      duration: '10m',
      preAllocatedVUs: 20, maxVUs: 80,
    },
  },
  thresholds: {
    http_req_failed:   ['rate<0.005'],
    http_req_duration: ['p(95)<500'],
  },
};

const BASE = __ENV.GATEWAY_URL || 'http://localhost:18080';
const TOKEN = __ENV.K6_TOKEN || '';

export default function () {
  const body = JSON.stringify({
    templateCode: 'vehicle', templateVersion: 1,
    orgNodeId: __ENV.ORG_NODE_ID,
    attributes: { make: 'Toyota', model: 'Land Cruiser', year: 2024 }
  });
  const res = http.post(`${BASE}/api/asset-core/assets`, body, {
    headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${TOKEN}` },
  });
  check(res, { 'status 2xx': r => r.status >= 200 && r.status < 300 });
}
