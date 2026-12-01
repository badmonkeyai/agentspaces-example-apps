# Requirements and the tests that prove them

Written for: reviewers who want each requirement tied to what the fleet test asserts, and the timings observed.

`CouncilSessionTest.theCommitteeSitsAcrossBrowsersANodeClerkAndWorkerdAndMinutesEveryDecisionOnce`
is the one fleet test; its four stages and the other rows follow.

| Row | What it asks | Where the test proves it |
| --- | --- | --- |
| JS-K-06 stage 1 | A static page joins over `wss` from an allowed origin and its session is established | the `gallery` event: `scheme` is `wss`, `connected`, `sessionFramesSent` positive (the driver waits for the first frame under the session key); the final `board` event carries every decision, minute, and Hansard sequence |
| JS-K-06 stage 2 | A Node service joins as the third voter of the ordered log; the leader dies mid-session; exactly once | the desk forms with the Node clerk leading; five motions are minuted; the Node clerk is killed; the survivors elect a Java clerk; five more motions are minuted; one minute and one receipt per motion from both Java views; both Java seats' logs agree on the first committed claim of every verdict |
| JS-K-06 stage 3 | A connector cell publishes a Durable Object and a table as AssetCards; a Java agent reads the table and records each decision through an invoke operation; a retry forced mid-invocation records once | the Archive's `up` event; the `workers://archive/do/Hansard` card with `recordDecision` in `invoke-ops` and the `kv/PRECEDENTS` card; each receipt names the precedent read and the Hansard sequence; on the last motion the test writes the Parliamentarian's invocation again under the same id the moment it sees it, and asserts the retry's answer equals the receipt, one result per id, and the Archive's `done` event reporting `durable` and `recorded` equal to the slate size |
| JS-K-06 stage 4 | Two browser pages open a `webrtc` connection through the RELAY seed; the relay counters stop rising for their traffic | the `caucus` event; `PeerNode.relayStats` for the two pages: positive after signalling, then a three-second quiet window and the same window around 25 notes and 25 echoes, with the burst adding nothing beyond the quiet window's background and far fewer than the fifty frames a relayed exchange would need |
| JS-K-06 resident tab | A browser senator bound in the worker votes from the browser | the `resident` event under the Citizen's PeerId; ten signed ballots issued by that peer in `votes`; eleven distinct voters on every motion; the `resident-state` event listing ten ballots cast from the tab |
| JS-K-06 Compose | A Compose recipe | `compose.yaml` and `docker/`, not run here ([What was and was not run](what-was-run.md)) |
| JS-Q-USA-01 | One import and one call from a page | `site/council.ts` `joinCouncil`, the snippet in [About](about.md), used by the gallery |
| Fleet model | One peer holds the key and serves every senator peer | the fixture on the Speaker's peer answered five personas times ten motions; every senator and the Speaker spoke on every motion |

Observed on 2026-11-04 on this workstation (Apple silicon, Node 25.8.2, Playwright 1.64.1 Chromium,
workerd 1.20261018.1, the 0.5.0 libraries from the local Maven repository): `mvn -o test -Dcouncil.required=true`
ran green five times in a row, one run at a time, with no preload (the driver launches Chromium with the mDNS
flag), taking 43.5, 70.9, 41.2, 44.9, and 39.9 s in surefire. The first of the five: the fleet, the gallery,
the resident tab, the Archive, and the caucus were up in 6.7 s, the desk formed in 2.0 s, the first five motions
were minuted and archived in 19.5 s, the surviving clerks elected a leader 1.7 s after the Node clerk was killed,
and the pages' relay counters moved by 0 frames during the 105 ms the 25 notes and 25 echoes took (16 frames of
signalling before, and 3 in the quiet window). Across the five runs the fleet was up in 5.7 to 6.8 s, the election
took 1.4 to 1.7 s, and the burst moved the counters by 0 frames every time. A motion takes 1 to 6 s from tabling to
its Hansard receipt with the fixture model, except that one motion in some runs takes about 31 to 33 s (see the
notes). On 0.4.0 (2026-10-18) three runs took 39.3 s to 71.3 s.
