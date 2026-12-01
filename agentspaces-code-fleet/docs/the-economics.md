# The economics, made concrete

Written for: Java developers who want to see how the bid functions route work, with a recorded run.

Each coder carries a cost model: a price per unit of difficulty, tripled for issues
outside its expertise. The backend specialist and the frontend specialist price their
own areas at 3 per unit and everything else at 9. The sweeper has no specialty: its
expertise string `any` matches no issue area, so its 2.0 per unit is tripled on every
issue and it prices everything at 6 per unit. That puts it under the specialists
off their area (9) and over them on their own (3), so it takes the infra work. When
the sweeper dies, its remaining infra issue has no cheap taker left, so a specialist
absorbs it at the mismatch penalty. The fleet pays more, on purpose, to keep the
migration moving rather than stall.

A recorded run (2026-11-04), abridged:

```
  ISSUE-1   backend   -> coder-backend    cost 6  (peer:zHB64ubkqo…, AGENT_ATTESTED)
  ISSUE-2   infra     -> coder-sweeper    cost 18  (peer:zDjVktTQbx…, AGENT_ATTESTED)
  ISSUE-3   frontend  -> coder-frontend   cost 12  (peer:z79kNcttZf…, AGENT_ATTESTED)
  ISSUE-5   infra     -> coder-sweeper    cost 6  (peer:zDjVktTQbx…, AGENT_ATTESTED)
  ISSUE-8   infra     -> coder-frontend   cost 36  (peer:z79kNcttZf…, AGENT_ATTESTED)   <- sweeper died; reassigned at penalty
  ...
changes per agent: {coder-backend=3, coder-frontend=4, coder-sweeper=2}

The sweeper died on ISSUE-8 (its bid was 24) after 2 changes.
Its lease lapsed and coder-frontend finished ISSUE-8 at cost 36.
9 of 9 issues allocated, with no central dispatcher.
```

When two specialists tie at 36, the lower claim stamp holds the issue, so the winner of
ISSUE-8 varies from run to run.
