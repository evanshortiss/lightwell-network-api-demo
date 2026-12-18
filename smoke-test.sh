#!/bin/sh
set -eu
cd "$(dirname "$0")"
port=${PORT:-18082}
url=http://127.0.0.1:$port/imports
log=$(mktemp)
body=$(mktemp)
utf16=$(mktemp)
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Dquarkus.http.port="$port" -jar target/quarkus-app/quarkus-run.jar >"$log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -f "$body" "$log" "$utf16"' EXIT
for i in $(seq 1 100); do
  kill -0 "$pid" 2>/dev/null || { cat "$log"; exit 1; }
  if grep -q "Listening on: http://127.0.0.1:$port" "$log"; then break; fi
  sleep 0.2
done
grep -q "Listening on: http://127.0.0.1:$port" "$log" || { cat "$log"; exit 1; }
check() {
  code=$(curl -sS --max-time 5 -o "$body" -w '%{http_code}' -H "Content-Type: $1" --data-binary "$2" "$url")
  printf '%s %s\n' "$code" "$(cat "$body")"
  [ "$code" = "$3" ] && [ "$(cat "$body")" = "$4" ] || exit 1
}
invalid='{"error":"Invalid order file"}'
check application/xml @samples/orders.xml 200 '{"orders":3,"units":12}'
sed 's/UTF-8/UTF-16/' samples/orders.xml | iconv -f UTF-8 -t UTF-16 > "$utf16"
check application/xml "@$utf16" 200 '{"orders":3,"units":12}'
check 'application/xml; charset=UTF-8' @samples/orders.xml 200 '{"orders":3,"units":12}'
check application/xml @samples/duplicate.xml 400 "$invalid"
check application/xml '<orders/>' 400 "$invalid"
check application/xml '<orders><order id="ORD-1001"><quantity>0</quantity></order></orders>' 400 "$invalid"
check application/xml '<orders><order id="ORD-1001"><quantity>2</quantity></order>' 400 "$invalid"
check application/xml '<orders><order id="ORD-1001"><quantity>2</quantity></order></orders><extra/>' 400 "$invalid"
check application/xml '<!DOCTYPE orders><orders><order id="ORD-1001"><quantity>1</quantity></order></orders>' 400 "$invalid"
check text/plain @samples/orders.xml 415 '{"error":"Expected application/xml"}'
