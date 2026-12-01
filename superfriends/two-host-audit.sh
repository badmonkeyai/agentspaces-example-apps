#!/bin/zsh
# PERF2 §4: the traffic audit across two hosts. Two containers on a bridge network stand in for
# two machines: each runs HostAudit over the same classpath (the workspace and ~/.m2 mounted at
# their own paths), host A seeding and writing, host B seeded from A and idle. Usage:
#   ./two-host-audit.sh [peersPerHost=3] [seconds=30] [load=20]
set -u
R="$(cd "$(dirname "$0")/../.." && pwd)"
SF="$R/agentspaces-example-apps/superfriends"
PEERS="${1:-3}"; SECONDS_="${2:-30}"; LOAD="${3:-20}"
IMAGE=eclipse-temurin:25-jre
NET=aspace-audit
A_IP=172.28.0.11; B_IP=172.28.0.12
# The audit's own classes travel by a copy under /private/tmp (the daemon sees that path; the
# workspace mount did not show up inside the containers); every dependency is a jar in ~/.m2.
STAGE=/private/tmp/aspace-audit
rm -rf "$STAGE" && mkdir -p "$STAGE" && cp -R "$SF/fleet-test/target/classes" "$STAGE/classes"
CP="/opt/audit/classes:$(cat /tmp/sf-cp.txt)"
MAIN=ai.badmonkey.agentspaces.superfriends.fleet.HostAudit
docker network inspect $NET >/dev/null 2>&1 || docker network create --subnet 172.28.0.0/24 $NET >/dev/null
docker rm -f aspace-host-a aspace-host-b >/dev/null 2>&1
run() { # name ip args...
  local name=$1 ip=$2; shift 2
  docker run -d --name "$name" --network $NET --ip "$ip" \
    -v "$STAGE:/opt/audit:ro" -v "$(readlink -f "$HOME/.m2"):$HOME/.m2:ro" $IMAGE \
    java -XX:+UseSerialGC -Xmx512m -cp "$CP" $MAIN "$@" >/dev/null
}
run aspace-host-a $A_IP bind=$A_IP:7900 peers=$PEERS expect=$((PEERS*2)) seconds=$SECONDS_ load=$LOAD
sleep 8
run aspace-host-b $B_IP bind=$B_IP:7900 seed=$A_IP:7900 peers=$PEERS expect=$((PEERS*2)) seconds=$SECONDS_ load=0
echo "== two hosts: $PEERS peers each, $SECONDS_ s windows, $LOAD writes/s on host A =="
docker wait aspace-host-a aspace-host-b >/dev/null
echo "-- host A ($A_IP)"; docker logs aspace-host-a 2>&1 | grep -E "^host|^idle|^load|^while|Exception|Error" | head -12
echo "-- host B ($B_IP)"; docker logs aspace-host-b 2>&1 | grep -E "^host|^idle|^load|^while|Exception|Error" | head -12
docker rm -f aspace-host-a aspace-host-b >/dev/null 2>&1
