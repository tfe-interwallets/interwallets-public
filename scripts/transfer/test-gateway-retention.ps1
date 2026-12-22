# Verify segment expiry on a disposable broker. No ports, external network or shared volumes.
$ErrorActionPreference = 'Stop'
$broker = 'iwexpiry' + [guid]::NewGuid().ToString('N')
$id = docker run --rm -d --network none --hostname localhost --name $broker --memory 768m `
    -e KAFKA_HEAP_OPTS="-Xms128m -Xmx256m" `
    -e KAFKA_NODE_ID=1 -e KAFKA_PROCESS_ROLES=broker,controller `
    -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER `
    -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@localhost:9093 `
    -e KAFKA_LISTENERS=CONTROLLER://localhost:9093,CLIENT://localhost:9092 `
    -e KAFKA_ADVERTISED_LISTENERS=CLIENT://localhost:9092 `
    -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=CONTROLLER:PLAINTEXT,CLIENT:PLAINTEXT `
    -e KAFKA_INTER_BROKER_LISTENER_NAME=CLIENT -e KAFKA_LOG_RETENTION_CHECK_INTERVAL_MS=1000 `
    -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 apache/kafka:4.0.0
if ($LASTEXITCODE -ne 0) { throw 'No arrancó el broker aislado' }
try {
    $probe = @'
set -euo pipefail
cd /opt/kafka/bin
server=localhost:9092
for i in {1..45}; do
  if (echo >/dev/tcp/localhost/9092) 2>/dev/null; then break; fi
  sleep 1
done
./kafka-topics.sh --bootstrap-server "$server" --create --topic gateway.access --partitions 1 --replication-factor 1 \
    --config cleanup.policy=delete --config retention.ms=15000 --config segment.ms=1000 \
    --config message.timestamp.type=LogAppendTime --config file.delete.delay.ms=1000
send() { echo "$1" | ./kafka-console-producer.sh --bootstrap-server "$server" --topic gateway.access; }
offset() { ./kafka-get-offsets.sh --bootstrap-server "$server" --topic gateway.access --time "$1"; }
send "synthetic-401"
test "$(offset earliest)" = gateway.access:0:0
test "$(offset latest)" = gateway.access:0:1
sleep 16
send "synthetic-403"
test "$(offset earliest)" = gateway.access:0:1
test "$(offset latest)" = gateway.access:0:2
echo "gateway.access: expired=1 retained=1 testRetentionMs=15000"
'@
    docker exec $id bash -ec ($probe.Replace("`r",''))
    if ($LASTEXITCODE -ne 0) { throw 'No se comprobó la caducidad selectiva' }
} finally {
    docker stop $id | Out-Null
}
