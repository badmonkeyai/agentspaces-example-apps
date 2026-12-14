# model-desk post

Written for: anyone editing this post.

[`index.html`](index.html) is the blog post on `model-desk`: what a fleet of three JVMs adds to one agent. It opens with
the value (section 01: four measured numbers and six "for example" cases), then the fleet, the desk and the four
moments. The post is about the fleet, not the agent framework: it links to the `ModelGraphAgent` post and does not
repeat it.

- **Figures** are inline SVG in the site's palette (ink `#292832`, lavender `#e4dcef`, green `#d7eac1`, yellow
  `#f2e9b8`): 1 the fleet, 2 the graph, 3 the kill and resume with the meter, 4 the review branches' timing (the one
  data chart; its bar colour `#5a4a8a` passes the dataviz palette validator on the `#fcfbf7` surface, and the stopped
  branch is hatched and labelled, not told apart by colour), 5 the approval across replicas, 6 the three checks.
  Each has a `<title>` and `<desc>`; the chart's bars carry hover titles, and its numbers are also in the table.
- **Numbers** are one run of `./run-demo.sh` (2026-12-12) and the ranges the fleet test measured. Its claims are what
  `ModelDeskTest` checks.
- **Code** is short snippets of space interactions only, abridged from [`model-desk/`](../../../model-desk/README.md):
  a `@SpaceTake` tool worker, the serve config, the customer's one call, the killer and the meter, the model server's
  config and `leave()`, the rules issuer and the refund desk, and the tools peer's gate config. Keep each to a few
  lines; no graph-building code.

To check the layout after an edit, render it headless and look:
`"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --window-size=1300,10500 --screenshot=page.png file://$PWD/index.html`.
