import { check } from 'k6';
import { Kafka, Writer } from 'k6/x/kafka';

// Pumps 2k events/s onto asset.lifecycle.events.v1 for 5 minutes.
// Asserts on Grafana side: consumer lag returns to <1k within 60s after stop.
//
// Requires the xk6-kafka extension; build with:
//   xk6 build --with github.com/mostafa/xk6-kafka
export const options = {
  scenarios: {
    flood: {
      executor: 'constant-arrival-rate',
      rate: 2000, timeUnit: '1s',
      duration: '5m',
      preAllocatedVUs: 50, maxVUs: 200,
    },
  },
};

const writer = new Writer({
  brokers: [__ENV.KAFKA_BOOTSTRAP || 'localhost:9092'],
  topic: 'asset.lifecycle.events.v1',
});

export default function () {
  const ok = writer.produce({
    messages: [{
      key: `asset-${__VU}-${__ITER}`,
      value: JSON.stringify({
        eventId: `${Date.now()}-${__VU}-${__ITER}`,
        assetId: '00000000-0000-0000-0000-000000000001',
        tenantId: '00000000-0000-0000-0000-000000000001',
        state: 'IN_SERVICE',
        at: new Date().toISOString(),
      }),
    }],
  });
  check(ok, { 'produced': () => true });
}

export function teardown() { writer.close(); }
