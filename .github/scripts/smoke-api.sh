#!/usr/bin/env bash
set -euo pipefail

api_url=${1:?Pass the API base URL}
quote_requests="${api_url%/}/api/quote-requests"

for attempt in {1..60}; do
  if status="$(curl --silent --max-time 2 --output /dev/null --write-out '%{http_code}' \
    --json '{}' "$quote_requests")" && [[ "$status" == 400 ]]; then
    break
  fi
  sleep 2
done

if [[ "$status" != 400 ]]; then
  printf 'The API never returned HTTP 400 for an empty quote request. Last status: %s\n' "$status" >&2
  exit 1
fi

response="$(curl --silent --show-error --max-time 20 --write-out $'\n%{http_code}' \
  --json @- "$quote_requests" <<'JSON'
{
  "name": "CI smoke check",
  "email": "api-smoke@example.test",
  "phone": "5145550100",
  "street": "123 Rue Principale",
  "city": "Chambly",
  "province": "QC",
  "postalCode": "J3L 1A1",
  "projectType": "RESIDENTIAL",
  "requestedWindowCount": 1
}
JSON
)"

status="${response##*$'\n'}"
if [[ "$status" != 201 ]]; then
  printf 'The API did not save the smoke-test quote request. HTTP status: %s\n' "$status" >&2
  exit 1
fi

python3 -c '
import json
import sys

quote = json.load(sys.stdin)
if quote.get("status") != "SUBMITTED" or not quote.get("quoteRequestId"):
    sys.exit("The API did not return the submitted quote request.")
print("The API saved and returned a quote request using PostgreSQL.")
' <<< "${response%$'\n'*}"
