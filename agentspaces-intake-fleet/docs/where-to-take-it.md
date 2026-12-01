# Where to take it

Written for: Java developers who want to grow the pipeline into an intake of their own.

Point the extractors at a real OCR or vision-LLM model behind the same
`Extraction` contract; add a human-review UI that reads the `ReviewItem`
queue; add the fleet console (`agentspaces-console`, not a dependency of this pom) and
wire it at the intake space for a live operator view and command-and-control. The stages
are decoupled by the space, so each scales and fails independently.
