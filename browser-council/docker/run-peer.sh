#!/bin/sh
# Starts one Java peer of the committee under Compose: the Spring application of CouncilPeer with
# the properties the in-process launcher (CouncilFleet) would have set. COUNCIL_MEMBERS names the
# three clerks' PeerIds once they are known (print them with `agentspaces-node id`); without it
# the peer sits its senators and forms no desk.
set -e
ROLE="${1:-speaker}"
KEYS="${COUNCIL_KEYS:-/keys}"
mkdir -p "$KEYS/$ROLE"
CP="/app/*:/app/lib/*"
PROPS="-Dcouncil.peer-name=$ROLE -Dagentspaces.keystore=$KEYS/$ROLE"
for G in $(echo "${COUNCIL_VOTE_GRANTS:-}" | tr ',' ' '); do
  I=${I:-0}; PROPS="$PROPS -Dagentspaces.security.grants.vote[$I]=$G"; I=$((I+1))
done
if [ -n "${COUNCIL_MODEL_SERVER:-}" ]; then
  PROPS="$PROPS -Dagentspaces.security.grants.model-serve[0]=$COUNCIL_MODEL_SERVER"
fi
if [ "$ROLE" = "speaker" ]; then
  J=0
  for O in $(echo "${COUNCIL_GALLERY_ORIGINS:-http://localhost:8787}" | tr ',' ' '); do
    PROPS="$PROPS -Dagentspaces.transport.ws.allowed-origins[$J]=$O -Dagentspaces.transport.wss.allowed-origins[$J]=$O"
    J=$((J+1))
  done
  PROPS="$PROPS -Dagentspaces.bind=0.0.0.0:7711 -Dagentspaces.transport.ws.enabled=true -Dagentspaces.transport.ws.bind=0.0.0.0:7712"
  PROPS="$PROPS -Dagentspaces.transport.wss.enabled=true -Dagentspaces.transport.wss.bind=0.0.0.0:7721"
else
  PROPS="$PROPS -Dagentspaces.bind=0.0.0.0:7713 -Dcouncil.seeds=${COUNCIL_SEED:-speaker:7711}"
fi
exec java $PROPS -cp "$CP" ai.badmonkey.agentspaces.examples.council.CouncilPeer "$ROLE"
