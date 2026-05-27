# Load tests (k6)

Run any scenario:

```bash
GATEWAY_URL=https://gateway.staging.equitrack.io \
K6_TOKEN=$(scripts/get-test-token.sh) \
ORG_NODE_ID=$(scripts/get-test-orgnode.sh) \
k6 run k6/auth-burst.js
```

## Scenarios

| Script                         | Profile                          | SLO gate                     |
| ------------------------------ | -------------------------------- | ---------------------------- |
| `auth-burst.js`                | 500 RPS / 2 min on /login        | p95 < 400 ms, err < 0.1%     |
| `asset-register-sustained.js`  | 100 RPS / 10 min on POST /assets | p95 < 500 ms, err < 0.5%     |
| `audit-consumer-flood.js`      | 2k msg/s / 5 min onto Kafka      | lag returns to <1k in 60s    |

## CI

Wired in `.github/workflows/loadtest.yml` (not yet committed — TODO). Runs nightly against a staging kind cluster; failures (threshold breach) post to Slack.

`audit-consumer-flood.js` requires the [xk6-kafka](https://github.com/mostafa/xk6-kafka) extension; build the binary with `xk6 build --with github.com/mostafa/xk6-kafka` and use it in place of stock `k6`.
