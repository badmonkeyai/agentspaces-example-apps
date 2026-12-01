# What happens in one inquiry

Written for: developers who want to follow one inquiry through the fleet, step by step.

1. An `Inquiry` lands in `inquiries` (from the console, the inquirer, or the test).
2. The chair lists the gather services with a live card, and asks the graph's `coverage` for the
   ticker. It skips the durable services whose knowledge is newer than the inquiry's
   `maxAgeMinutes` (never the perishable ones: posts, sentiment, buzz). It writes one request per
   remaining service to `tasks`, and an `EvidenceExpected` to `knowledge`.
3. Each service takes its request, asks the graph what is already known, and makes one model call.
   It writes its findings, entities and relations (every one with a source) to `knowledge`, and
   completes with a `ServiceDone`. Sentiment also feeds a push-sum epoch.
4. A `@SpaceJoin` fires once when every expected `ServiceDone` is in (the settled sentiment
   estimate is an optional part). A `@Propose` opens `position:<inquiryId>` with buy, sell, hold
   and a quorum of three.
5. Each vendor peer's `@Ballot` reads the inquiry's findings and the graph's timeline and
   contradictions. It asks its own model for a thesis, writes the `Thesis` and casts one ballot.
6. `@OnDecision` on the planner returns the approval (simulated), or opens a leased window and
   waits for a person's `Approval` from the console or the analyst UI. Then:
   - the approval's reaction returns the `TradeOrder`, once per decision;
   - three executors race under `@OrderedTake` on an orders log, whose quorum formed at startup
     from the desk volunteers' cards;
   - exactly one `Fill` commits;
   - a `@SpaceReduce` folds it into the `PositionBook`.
7. The fill, or the lapse of the window, commissions the chart and the dossier. The dossier's
   Evidence, Theses, Decision, Position, Sentiment and Sources sections are generated from the
   space. The dossier's reaction commissions the Marp deck and writes the `InquiryClosed` ledger
   line.

## The second inquiry, and the newcomer

- A second inquiry about the same ticker runs only the perishable services.
- A `search` peer started mid-session is in the next inquiry's plan within seconds.
- The `tasks` space is an AUCTION: each peer bids its vendor's token price for a task.
  `social-sentiment`, which both grok and gpt offer, goes to grok's lower home bid while grok is
  up, and to gpt when it is not.
