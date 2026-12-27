# model-desk report

[`index.html`](index.html) is the report on `model-desk` (2026-12-11): what a fleet of three JVMs adds to one agent. It
follows the report skeleton in [CONTRIBUTING.md](../../../CONTRIBUTING.md#experiment-reports): the answer, the setup with
the fleet and the desk, then the results table and the four moments. It is about the fleet, and links to the
`ModelGraphAgent` post for the agent framework.

- **Figures** are inline SVG in the site's palette (ink `#292832`, lavender `#e4dcef`, green `#d7eac1`, yellow
  `#f2e9b8`): 1 the fleet, 2 the graph, 3 the kill and resume with the meter, 4 the review branches' timing (the one
  data chart; its bar colour `#5a4a8a` passes the dataviz palette validator on the `#fcfbf7` surface, and the stopped
  branch is hatched and labelled as well as coloured), 5 the approval across replicas, 6 the three checks.
  Each has a `<title>` and `<desc>`; the chart's bars carry hover titles, and its numbers are also in the table.
- **Numbers** come from the "Measurements" table in [`model-desk/README.md`](../../../model-desk/README.md) (one run of
  `./run-demo.sh`, committed in c44ee87), and the claims behind them are what `ModelDeskTest` checks.
- **Code** is short snippets of space interactions only, abridged from [`model-desk/`](../../../model-desk/README.md):
  a `@SpaceTake` tool worker, the serve config, the customer's one call, the killer and the meter, the model server's
  config and `leave()`, the rules issuer and the refund desk, and the tools peer's gate config. Keep each to a few
  lines; no graph-building code.

To check the layout after an edit, render it headless and look:
`"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --window-size=1300,10500 --screenshot=page.png file://$PWD/index.html`.
