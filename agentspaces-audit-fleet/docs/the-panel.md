# The panel, made concrete

Written for: Java developers who finished the code fleet and read the audit fleet next.

Four planted problems in a release candidate, and how the trust-weighted panel
lands on each:

```
  SEC-1  SECURITY  CRITICAL -> CONFIRMED (confirm 3 / dismiss 0)   clear to all
  LIC-1  LICENSING HIGH     -> CONFIRMED (confirm 3 / dismiss 0)   backed across fields
  PRIV-1 PRIVACY   MEDIUM   -> CONFIRMED (confirm 2 / dismiss 1)   licensing dissents; security backs it
  SEC-2  SECURITY  LOW      -> DISMISSED (confirm 1 / dismiss 2)   only its author believes it

  risk verdict: HIGH   (a confirmed CRITICAL finding)
```

`PRIV-1` is the interesting one: the licensing specialist discounts a privacy
finding enough to vote it down, but the privacy and security specialists confirm
it, 2-to-1. `SEC-2` is the mirror image — a low-confidence finding that only its
own author stands behind, dismissed by the panel. Neither outcome was any single
agent's decision.
