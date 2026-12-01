# Notes

Written for: developers adapting this example to a deployment.

- The ordered log's member set is fixed and the starter cannot infer it, so `Billing.formDesk`
  registers the coordinator on each billing peer once all peers are up, under the clerk's own
  attested identity, and then binds the clerk. Everything else binds as an ordinary Spring bean.
- Under `agentspaces.identity.agent-keys: subordinate`, every agent signs its own records, so
  the ledger shows `judge@peer:...`, `billing-clerk@peer:...`, and `AGENT_ATTESTED`.
- `SpringApplicationBuilder.properties(...)` sets default properties, the lowest-priority
  source. `application.yml` therefore leaves `example.peer-name`, `example.seeds`,
  `example.concern`, and `example.console-port` to the launcher.
- Delivery is at least once outside the `billing` space: a judgment could in rare cases be
  produced twice; it is idempotent per ticket and attempt. Reads come from the local replica.
- The `model-requests` and `verdicts` spaces' admission and the `mtls` profile are what a
  deployment adds; the example runs `dev-local` on loopback. The `model-serve` grant is already
  in force: `JevFleet.Fleet.start` sets it on every peer.
- The drafter's take lease is 20 s and its model wait is 15 s. `TakeLeaseAdvisor` renews the take once
  before a non-streamed call, so the wait has to end inside the lease; the library's default wait of
  120 s would not, and `Drafter.LEASE` and the drafter bean check this at start. A deployment with
  slower models lengthens both together, the `@SpaceTake` lease and the `timeout`, and keeps the
  wait the shorter. A long lease slows recovery: the test waits the whole lease out.
- The billing desk has two members and Raft commits on a majority, so the desk commits only
  while both billing peers are up. That is the design here, and the option is a third clerk: a
  third billing peer in `Billing.formDesk`'s member list lets one of the three die. The example
  keeps two.
- `model-server`, `judge-lead` and `console` are single instances. A second `model-server` peer
  would take a request whose server died, with the next attempt number; the judge and the reducer
  have no second instance in this example.
- A reduce shows two accumulators for a key between a successor's write and its predecessor's
  retirement. `JevFleet.quality` and `Ledger` both read through `Reductions.current`, so the
  helper and the ledger each report the newest one.
