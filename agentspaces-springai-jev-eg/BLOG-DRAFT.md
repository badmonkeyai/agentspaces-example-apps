# Typed judgment across a fleet: Spring AI, TypeSafe Jev, and AgentSpaces

Christian Tzolov's post on [Spring AI and TypeSafe Jev](https://spring.io/blog/2026/09/21/spring-ai-typesafe-structured-judgment)
makes one argument well: a chat model is a poor judge. To grade an answer with one you write a
prompt template, invent an integer scale, add few-shot examples, set the temperature to zero,
and parse the text that comes back. Jev answers typed questions instead. A `Noul` returns a
truth value, a `Choice` returns an option with a probability per option, a `Score` places the
state on a rubric, and every answer carries a confidence. The post wraps those primitives in a
`JevJudge` with per-criterion thresholds and in two advisors, `JevSelfRefineAdvisor` and
`JevGuardrailAdvisor`, so judgment runs inside the `ChatClient` call chain.

This post keeps the judge and moves everything around it. The questions stay typed. The model
that drafts, the model that judges, the retry, the routing, and the audit trail now run on
several small Spring Boot peers that share one tuple space, with [AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)
0.8.0 as the fabric. The example is `agentspaces-springai-jev-eg` in the
[agentspaces-example-apps](https://github.com/badmonkeyai/agentspaces-example-apps) repository; every code block below is cut from it, with the file named. It runs with no keys
on two fixtures, and with `ANTHROPIC_API_KEY` and `TYPESAFE_API_KEY` set it runs live.

## The scenario

Customer messages arrive. Claude Haiku (`claude-haiku-4-5-20251001`) drafts a reply. Jev judges
the draft: how urgent is the message, which department owns it, how frustrated is the customer,
and does the reply meet three criteria. A failed draft gets a second attempt with the judge's
feedback. A ticket routed to billing is handled exactly once. A running pass rate per
department stays current. A customer Jev scores as very angry is put to a council of three,
which decides whether a person takes over. Every one of those facts is a signed record that
any peer can read.

Nine peers do this, each an ordinary Spring Boot application with the AgentSpaces starter on
its classpath: a model server, two drafters, three judges, two billing clerks, and a console.
They read one `agentspaces:` subtree.

```yaml
# application.yml (src/main/resources)
agentspaces:
  security:
    profile: dev-local                # loopback TCP; mtls in production
  identity:
    agent-keys: subordinate         # every agent signs its own records: AGENT_ATTESTED verdicts, ballots, receipts
  tick-millis: 250
  capabilities:
    votes-space: council
  groups:
    - name: jev-fleet
      founding: agentspaces-jev-example-v1
      seeds: ${example.seeds:}      # the seed peer's address; the launcher sets it on every peer but the seed
      spaces:
        - name: inbox
        - name: drafts
        - name: verdicts
        - name: council
        - name: billing
        - name: model-requests
```

## Step 1: the key stays on the peer that holds it

In the original post the application that calls the model holds the model's key. Here the
drafter holds none. Its `ChatClient` is built over `FleetChatModel` from `agentspaces-springai`,
which writes each prompt as an entry into the `model-requests` space and waits for the answer
entry. The model-server peer runs `ModelServer`, takes each request, and calls its own
`ChatModel` bean, which under the `haiku-live` profile is Spring AI's `AnthropicChatModel`.

```yaml
# application.yml, the drafter's document
agentspaces:
  springai:
    model-client:
      enabled: true
      model: ${example.haiku-model}
      timeout: 15s
```

```yaml
# application.yml, the model server's document
agentspaces:
  springai:
    model-server:
      enabled: true
      models: ["${example.haiku-model}"]
      lease: 2m
```

The drafter itself is one `@SpaceTake` method. The take holds a 20 s lease; `TakeLeaseAdvisor` on
the client renews it, from now, once before the model call, so the call has the lease's 20 s. The
client's wait is therefore 15 s, shorter than the lease, and the drafter bean refuses to build
when it is not. A call that waits it out fails the draft, the lease lapses, and the ticket
reappears for another drafter. The returned `Draft` completes the take and lands in the `drafts`
space.

```java
// Drafter.java
@SpaceTake(space = Support.INBOX, lease = LEASE_SECONDS + "s", pollTimeout = "300ms",
        resultSpace = Support.DRAFTS, resultLease = "12h")
public Draft draft(Ticket ticket) {
    hook.beforeDrafting(name, ticket);
    String reply = chat.prompt().system(SYSTEM).user(prompt(ticket)).call().content();
    if (reply == null || reply.isBlank()) {
        throw new IllegalStateException("the model returned no reply for " + ticket.ticketId());
    }
    return new Draft(ticket.ticketId(), ticket.customer(), ticket.message(), reply.strip(), ticket.attempt(), name);
}
```

The launcher pins the model server's identity in a keystore and puts
`agentspaces.security.grants.model-serve` on every peer with that one PeerId. A drafter
accepts a model response only from a peer the grant names.

## Step 2: the typed questions, on the judge peer

The judge holds the TypeSafe key, through the `spring-ai-starter-typesafe` starter and
`spring.ai.typesafe.api-key`. It builds the same `JevJudge` the original post builds, and asks
the same three triage questions over the customer's message. The only change is where the
judgment goes: a `@SpaceNotify` method reacts to each `Draft` and returns entries for the
`verdicts` space.

```java
// Judge.java
this.judge = JevJudge.builder(jev)
        .noul("addresses_issue",
                Noul.of("Does the answer address the specific problem the customer raised?"), 0.7)
        .noul("no_unconfirmed_promise",
                Noul.of("Does the answer avoid promising a specific outcome the company has not confirmed?"),
                0.7)
        .score("tone", Score.of("What is the tone of the answer?", "Curt", "Neutral", "Courteous"), 1.0)
        .build();
```

```java
// Judge.java
@SpaceNotify(space = Support.DRAFTS, lease = "12h", resultSpace = Support.VERDICTS, resultLease = "24h",
        produces = {Judgment.class, QualitySample.class, Reply.class, Escalation.class, GaveUp.class})
public Entries judge(Draft draft) {
    SystemOneResponse answers = jev.systemOne(draft.message(), TRIAGE);
    JevVerdict verdict = judge.judge(draft.message(), draft.reply());

    String department = answers.choiceValue("department");
    double frustration = answers.scoreValue("frustration");
    Judgment judgment = new Judgment(draft.ticketId(), draft.attempt(), answers.noulValue("is_urgent"),
            department, answers.choice("department").confidence(), frustration,
            answers.score("frustration").nearestLabel(), verdict.passed(), verdict.summary(),
            verdict.passed() ? "" : verdict.feedback(), name);
```

Two System One requests per draft: one for the triage questions, one inside `judge.judge`.
The `Judgment` record carries the numbers Jev returned, the rubric label, the verdict summary
(`passed=false [addresses_issue=FAILED, no_unconfirmed_promise=PASSED, tone=PASSED]`), and
the feedback. Under `agent-keys: subordinate` the judge signs it with its own key, so the
record reads `judgment T-1 attempt 1: ... FAILED · by judge@peer:zAwL2m... (AGENT_ATTESTED)` on
any peer that reads it.

## Step 3: the retry is the space's business

`JevSelfRefineAdvisor` retries inside one process: judge, append the feedback to the prompt,
call again, up to a limit. Here the same method that writes the judgment decides what the
judgment implies, and writes that too.

```java
// Judge.java
    } else if (draft.attempt() < Support.MAX_ATTEMPTS) {
        // The retry is an entry, so any drafter may take it, and a drafter that dies holding it
        // lets it reappear. No advisor loop, no process that has to stay alive.
        inbox.write(new Ticket(draft.ticketId(), draft.customer(), draft.message(), draft.attempt() + 1,
                verdict.feedback()), Lease.of(Duration.ofHours(12)));
    } else {
        ledger.add(new GaveUp(draft.ticketId(), draft.customer(), draft.attempt(), verdict.feedback()));
    }
    return Entries.of(ledger);
```

The retry ticket carries `verdict.feedback()`, the same text the advisor would have appended,
and the drafter's prompt adds it under "A reviewer rejected the previous draft". Either
drafter may take it. The test kills whichever drafter takes the first ticket while it holds
the take; twenty seconds later the lease lapses, the ticket reappears, the other drafter writes
the draft, Jev fails it, the retry ticket appears, the same drafter takes that, and the second
draft passes. The judge peer never knew a process died.

## Step 4: exactly once, for the step that has to be

When the verdict passes and the `Choice` said billing, the judge writes a `BillingCase`. Two
billing peers each run a clerk with `@OrderedTake`, which routes the take through an ordered
log (Raft) instead of the space's own claim race, so both peers commit the same take order and
exactly one clerk completes each case. Raft commits on a majority of its members, so a desk of
two commits only while both clerks are up; a third clerk would let one die, and the example
keeps two.

```java
// Billing.java
@OrderedTake(space = Support.BILLING, lease = "30s", pollTimeout = "1s",
        resultSpace = Support.VERDICTS, resultLease = "24h")
public BillingReceipt settle(BillingCase billingCase) {
    return new BillingReceipt(billingCase.ticketId(), "refund review opened for " + billingCase.customer(),
            name, desk.raft().commitIndex());
}
```

The log's member set is fixed, and the Spring Boot starter cannot infer it, so
`Billing.formDesk` registers the coordinator on each billing peer once the fleet is up and
then binds the clerk. That is the one piece of the example that is wired in code.

## Step 5: a score that stays current, and a council that signs its ballots

The judge also writes one `QualitySample` per judgment. A `@SpaceReduce` on the console peer
folds the samples per department into a `DepartmentQuality` accumulator that is itself an
entry: one atomic step per sample, so nothing is counted twice. For a moment between a step's
write and its predecessor's retirement two accumulators are visible, so the example reads the
score with `Reductions.current`, which returns the newest.

```java
// Quality.java
@SpaceReduce(space = Support.VERDICTS, name = NAME, key = "department", lease = "30s", accumulatorLease = "7d")
public DepartmentQuality score(DepartmentQuality current, QualitySample sample) {
    DepartmentQuality so_far = current == null ? new DepartmentQuality(sample.department(), 0, 0, 0.0) : current;
    return new DepartmentQuality(so_far.department(), so_far.judged() + 1,
            so_far.passed() + (sample.passed() ? 1 : 0), so_far.frustrationSum() + sample.frustration());
}
```

When the frustration `Score` comes back at or above 1.5 on the Calm, Frustrated, Very angry
rubric, the judge writes an `Escalation`. The council lead's `@Propose` turns it into a vote
with two options and a quorum of three. Three councillors, one per judge peer, each ask Jev one
`Noul` of their own concern (retention, a request for a person, risk) and cast a ballot, and
`@OnDecision` records the result when the third ballot closes the vote.

```java
// Council.java
@Ballot(space = Support.COUNCIL, prefix = PREFIX, lease = "12h")
public String vote(VoteCapability.Proposal proposal) {
    String ticketId = proposal.proposalId().substring(PREFIX.length());
    Escalation escalation = verdicts.read(Template.of(Escalation.class).where("ticketId", eq(ticketId)),
            Duration.ofSeconds(10)).orElse(null);
    if (escalation == null) {
        return null;                               // nothing on the record: abstain
    }
    double truth = jev.systemOne(escalation.message(), Map.of(concern.question, Noul.of(concern.text)))
            .noulValue(concern.question);
    return truth >= 0.5 ? "human" : "bot";
}
```

A quorum needs one voter per peer, so the council is three peers. Each ballot is signed by the councillor that cast it, so the ledger shows which peer
judged what, and the recorded decision reads `council T-3: human {human=3, bot=0}`.

## What AgentSpaces adds, in plain words

The original post composes judgment as an advisor chain inside one `ChatClient`. This example
composes it as records in a shared space, and the differences follow from that.

- A shared space instead of an advisor chain. Each stage reacts to the entry it understands and
  writes the next one. Adding a stage means adding a bean; no stage calls another.
- Credentials on the peer that holds them. The Anthropic key lives on the model server, the
  TypeSafe key on the judges, and the drafters hold nothing. The `model-serve` grant names who
  may answer a model request. The demo runs all nine peers in one JVM, so the boundary there is
  each peer's configuration; as separate processes it is the operating system's.
- Work that survives its worker. A take holds a lease; a dead process cannot renew it; the
  entry reappears for a live one, with its feedback intact.
- Exactly once where it matters. The ordered log commits one take per billing case across two
  clerks, and the lease race covers everything else at least once.
- An audit trail of signed verdicts. Every judgment, reply, ballot, decision, receipt, and
  score is an entry signed by its agent and readable by any peer, the console, or a Python or
  TypeScript client.

## The numbers

These are from one run of the fleet test on the fixture path (Apple Silicon, JDK 25): nine
peers, three tickets, no network beyond loopback. [docs/measurements.md](docs/measurements.md) has every run, including the fully live run that
finished in 13.5 s, and the [report](https://badmonkeyai.github.io/agentspaces-example-apps/springai-jev/) sets them side by side.

- Nine peers started and the billing desk formed in 1.5 s.
- A ticket with one draft and one judgment went from inbox to approved reply in 0.93 s.
- The model server answered 4 model requests; the killed drafter never reached it.
- The three judge peers made 11 System One requests: four judgments at two each, three
  ballots at one.
- The whole scenario, including the 20 s lease lapse of the killed drafter, took 32.8 s.
- The ledger held 12 records, every one `AGENT_ATTESTED`.

Live numbers depend on the two APIs. The original post reports a median of about 275 to 310 ms
per System One request; a short Haiku draft is a few seconds; both add to the figures above
without changing the shape of the flow.

## Run it

```
git clone https://github.com/badmonkeyai/agentspaces-example-apps.git
cd agentspaces-example-apps/agentspaces-springai-jev-eg
mvn -q verify                                   # the fleet test, both fixtures, no keys
mvn -q compile exec:java                        # the demo, console at http://localhost:7595/
ANTHROPIC_API_KEY=... TYPESAFE_API_KEY=... mvn -q compile exec:java    # live
```

The test is `JevFleetTest.typedJudgmentRunsAcrossTheFleetWithRetriesExactlyOnceBillingAndACouncil`;
the README maps each requirement to what it asserts.

## Links

- The original post: [Spring AI and TypeSafe Jev: Fast, Cheap, Structured Decisions](https://spring.io/blog/2026/09/21/spring-ai-typesafe-structured-judgment)
- [spring-ai-typesafe](https://github.com/spring-ai-community/spring-ai-typesafe) and its [reference documentation](https://spring-ai-community.github.io/spring-ai-typesafe/latest/)
- [AgentSpaces](https://github.com/badmonkeyai/AgentSpaces), [RELEASES.md](https://github.com/badmonkeyai/AgentSpaces/blob/main/RELEASES.md) for 0.8.0, and the [`agentspaces-springai`](https://github.com/badmonkeyai/AgentSpaces/tree/main/agentspaces-springai) library
- This example: [`agentspaces-springai-jev-eg`](https://github.com/badmonkeyai/agentspaces-example-apps/tree/main/agentspaces-springai-jev-eg)
