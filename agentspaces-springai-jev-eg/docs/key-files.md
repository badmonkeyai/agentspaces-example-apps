# Key files

This document names the example's key source files and what each one holds, for a first read of the code.

| File | What it is |
|---|---|
| `src/main/java/.../Support.java` | The records and the space names |
| `src/main/java/.../Drafter.java` | The `@SpaceTake` model worker over `FleetChatModel` |
| `src/main/java/.../Judge.java` | The typed questions, the `JevJudge`, and what the judgment implies |
| `src/main/java/.../Council.java` | `@Propose`, `@Ballot`, `@OnDecision`: the human-or-bot vote |
| `src/main/java/.../Billing.java` | `@OrderedTake` clerk and the desk's Raft log, formed in code |
| `src/main/java/.../Quality.java` | `@SpaceReduce`: the running score per department |
| `src/main/java/.../Ledger.java` | The console peer's read of every signed record |
| `src/main/java/.../FixtureHaiku.java`, `FixtureJev.java` | The two stand-ins |
| `src/main/java/.../JevFleet.java` | The nine applications, the launcher, the demo |
| `src/main/resources/application.yml` | One `agentspaces:` subtree; a document per role; the two live profiles |
| `src/test/java/.../JevFleetTest.java` | The fleet test |
| `BLOG-DRAFT.md` | A draft post for Spring developers |
