# Measurements

This document lists what one run of the model desk demo measured, each quantity against the goal set for it.

One run of the demo:

| Quantity | Measured | Goal |
|---|---|---|
| Kill to first node on the other replica | 60.2 s | the take lease (60 s) plus under 5 s |
| Quorum reached (2 of 3), from the run tree | 0.81 s | under 2 s |
| Tokens per run, killed vs not killed | 1,405 vs 1,405 | equal |
| `openTicket` executions per run | 1 | 1 |
| Leave reaches the other members (card withdrawn) | 0.85 s (0.5 to 1.1 s across runs) | under 1 s |
| Rejoin to card visible again | 0.10 s | under 5 s |
| Resume after the desk's decision | 0.68 s | under 2 s |
| Rule version 2 in force on all three JVMs | 0.12 s | under 2 s |
| Model calls on a screened-out case | 0 | 0 |
