# Run the operations center

Written for: developers who run the demo, staff the console, or run the tests.

```
./run-demo.sh                     # scripted models, simulated operator, exits when both incidents close
./run-demo.sh --watch             # the same, then keeps the fleet and the console up
OPSCENTER_OPERATOR=console ./run-demo.sh --watch   # a person approves from the console
OPENAI_API_KEY=sk-... ./run-demo.sh                # live models through Spring AI's OpenAI client
```

The console is at `http://localhost:7820/` (operator token `opscenter-operator`). The twelve
peers listen on 7800 to 7811. Move either off a port another program holds with
`OPSCENTER_CONSOLE_PORT=7920 ./run-demo.sh` or `OPSCENTER_BASE_PORT=7900 ./run-demo.sh`.

Every wait in the demo and the fleet test is a liveness ceiling: it returns as soon as the entry
appears, and gives up only after three times what an idle laptop needs. On a very busy machine,
stretch the ceilings further with `MAVEN_OPTS=-Dopscenter.wait.scale=6 ./run-demo.sh` or
`mvn test -Dopscenter.wait.scale=6`. Its
Incidents panel shows the stage of every incident, from open through diagnosed, under review,
decided, approved and executed to closed (`closed: remediated` or `closed: rejected`). Its
"Raise incident" command writes an incident the way a monitor would; the source list includes
`payments-vault`, whose scripted incident the panel rejects. Its "Approve remediation"
command is the human gate: the console peer writes a signed approval that names the
authenticated operator (the single static token audits as `operator`), and the dispatcher
reacts to it. The gate follows the risk panel. The command refuses an incident the panel
rejected, or has not decided yet, with the reason in the reply and a record in `c2-audit`, and
the dispatcher refuses an approval entry for such an incident that arrives some other way.
Its "Broadcast directive" form writes into `fleet-control` (see the spaces below).

Tests: `mvn test` runs seven tests: five scripted-model checks and two fleet tests. The
first fleet test runs the whole scenario over loopback TCP, including the worker death and
the planner's actions. The second staffs the console and checks that a remediation the
quorum rejected is never executed on a human approval. Both fleet tests together take
about 40 seconds (41 seconds in all on 2026-11-04).
