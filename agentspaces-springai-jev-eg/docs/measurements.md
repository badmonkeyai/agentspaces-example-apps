# Numbers measured on the fixture path

Written for: developers who want to know how long the fixture run takes and what it counts.

## On AgentSpaces 0.7.0 (2026-12-01)

One run each on an Apple M5 laptop, JDK 25, load average about 3. Every AgentSpaces artifact
resolved from Maven Central at 0.7.0. The counts match the earlier record exactly.

| Measure | `mvn verify` (fixtures) | Demo, fixtures | Demo, live Haiku + fixture Jev | Demo, fully live (run B) |
|---|---|---|---|---|
| Nine peers started | 1.8 s | 1.5 s | 1.6 s | 1.7 s |
| T-1 settled after submission | | 2.3 s (reply, attempt 2) | 2.6 s (reply, attempt 1) | 5.2 s (reply, attempt 2) |
| T-2 settled after submission | 0.92 s (inbox to approved reply) | 1.3 s | 4.6 s | 4.7 s (reply, attempt 1) |
| T-3 settled after submission | | 2.4 s (billing receipt) | 7.2 s (given up after 2 drafts) | 6.7 s (billing receipt, attempt 2) |
| Model requests served | 4 | 4 | 5 | 5 |
| System One requests (three judges) | 11 | 11 | 11 | not counted (live Jev) |
| Whole run | 33.2 s (includes the 20 s lease lapse of the killed drafter) | 10.1 s | 14.0 s | 13.5 s |
| Ledger lines, every one signed | 12 | 12 | 11 | 13 |

The live runs used `claude-haiku-4-5-20251001`. With no TypeSafe key, the fixture Jev judged
Haiku's real drafts with its keyword rules, failed both T-3 drafts, and the fleet gave the ticket
up; the council still sent T-3 to a person, 3 to 0.

**Fully live, Haiku and Jev (2026-12-01, two runs).** Run B is the column above: Jev failed T-1's
first draft on `no_unconfirmed_promise` (0.28, threshold 0.70) and T-3's on `addresses_issue`
(0.42); both retries carried that feedback and passed, both billing cases committed once, and the
council voted 3 to 0 for a person. Run A, a minute earlier, went the other way: Jev failed both
drafts of both billing tickets (T-1 rated Calm, urgency 0.37), so the fleet gave both up and only
T-2 got a reply; it took 14.6 s. Haiku's drafts differ run to run, and Jev judges each on its own. The demo prints these numbers itself since
2026-12-01; the test prints its own.

## The earlier record (2026-11-04)

From one run of `mvn verify` on a laptop (Apple Silicon, JDK 25) on 2026-11-04, printed at the
end of the test. The counts repeat from run to run; the timings move with the machine and its
load. The live figures depend on the two APIs: the original post reports a median of about
275 to 310 ms per System One request, and a short Haiku draft is a few seconds.

| Measure | Value |
|---|---|
| Nine peers started, desk formed | 1.5 s |
| T-2, one draft and one judgment, from inbox to approved reply | 0.93 s |
| Model requests served by the model server | 4 (the killed drafter never reached the model) |
| System One requests across the three judge peers | 11: four judgments at two requests each, three council ballots at one |
| Whole scenario, including the 20 s lease lapse of the killed drafter | 32.8 s |
| Ledger lines, every one signed | 12 |
