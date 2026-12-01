# Numbers measured on the fixture path

Written for: developers who want to know how long the fixture run takes and what it counts.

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
