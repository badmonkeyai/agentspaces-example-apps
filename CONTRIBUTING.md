# Contributing to the AgentSpaces example apps

Thank you for your interest in contributing. The AgentSpaces example apps are
an Apache 2.0 project from Bad Monkey, Inc., and everything in this repository
stays Apache 2.0.

This repository holds standalone example applications built on the released
AgentSpaces libraries: twelve example projects (four teaching fleets, seven
framework showcases, and the ScienceLab notebook tour), and the experiment reports in `docs/reports/`. The libraries themselves live elsewhere:
the coordination fabric in the
[AgentSpaces core repository](https://github.com/badmonkeyai/AgentSpaces), and
the framework integrations in their own repositories (for example
[agentspaces-springai](https://github.com/badmonkeyai/agentspaces-springai) and
[agentspaces-langchain4j](https://github.com/badmonkeyai/agentspaces-langchain4j)).

## Before you start

- **Questions and ideas** are welcome as [GitHub issues](https://github.com/badmonkeyai/agentspaces-example-apps/issues).
- **Security issues** must not be filed as public issues. See
  [SECURITY.md](SECURITY.md) for private reporting.
- **Code of conduct:** by participating you agree to the
  [code of conduct](CODE_OF_CONDUCT.md).

## The rules a change must keep

- **Each example stays standalone.** Every app is its own Maven (or Node)
  project with its own `pom.xml`, and it must build and run when copied out
  of this repository. There is no shared parent POM. Don't add one.
  Each app folder carries its own copy of the Apache 2.0 `LICENSE`; a new
  example gets one too.
- **Examples use released libraries.** An example depends on AgentSpaces
  versions published to Maven Central (or npm), not on code in this
  repository. A change that needs a new library feature is a ticket against
  that library first.
- **No key needed to run.** Every example runs on a laptop with no API key:
  scripted or fixture models stand in for real ones and keep the run
  deterministic. A real model is opt-in, read from an environment variable,
  and never written to a file in the repository.
- **No secrets, no personal data.** Don't commit keys, tokens, keystores,
  `.env` files, local paths, or real people's data. Corpora and fixtures are
  fictional.
- **READMEs keep the shape.** Each example's README has a title, one
  paragraph, a quick start that works, "What it is", "Add it to your build",
  "Where to read next", and "License". Longer material goes in that example's
  `docs/` folder. `node tools/docs-lint.mjs <example>` checks the shape.

## Building and testing

Each example builds and tests on its own. For a Maven example:

```bash
cd agentspaces-petclinic-fleet
mvn -B -ntp verify
```

Check an example's README and docs before you push:

```bash
node tools/docs-lint.mjs agentspaces-petclinic-fleet
node tools/docs-lint.mjs --links --md agentspaces-petclinic-fleet
```

Most examples need Java 21 and Maven. `superfriends` needs Java 25 and the
Clojure CLI for its graph peer. `browser-council` needs Node 22 and the built
`agentspaces-typescript` workspace. Each README lists its own prerequisites.

The tests start real peers on loopback. Give every test that starts a peer a
timeout, close every peer when the test ends, and don't depend on a fixed port
being free.

## Experiment reports

`docs/reports/` is a static site published to GitHub Pages by
`.github/workflows/pages.yml`. A report keeps the Bad Monkey header, footer and
colours, with its assets inside `docs/reports/`, and every report follows the
same skeleton, so a reader finds the answer in the same place each time:

1. One line: the example, the date, the AgentSpaces version the run used (from
   its pom), and the models.
2. Question: what we wanted to know, in one or two sentences.
3. Answer: two to four sentences with the numbers, including the runs that
   failed or disagreed.
4. Setup: the peers, models, data and machine, how many runs, and the exact
   commands.
5. Results: one table per measure, every run in it, with units. A source line
   under each table names the file its numbers come from.
6. What it means: what the numbers show, against a baseline or the original post.
7. Scope: what this run covered, such as the sample size, the fixtures and the
   paths it ran.
8. What we found: the bugs and fixes, each linked to its test or commit.
9. Run it yourself: the commands and a link to the README.
10. Credits and sources.

We write reports with plain section headings, a one-colour headline, and tables
for numbers, with no stat tiles or notes in the margin. Every number comes from
a file in the repository (a measurements file, a results page, a test, or a
commit), and the page cites it; a claim without a record either gets one or
comes out. A report states what the run did and links the product once, in the
footer. Before you publish, run `npx -y github:AdrianKrebs/design-slop-cop <url>`
on the page served locally; the four reports score 0. A generated report, such
as a superfriends dossier or the ScienceLab page, follows the same order: the
answer first, the evidence once, and the provenance in a collapsed block.

## Pull requests

Open an issue first for anything beyond a fix. Keep the change small, add or
update the test that shows it works, and sign off your commits (DCO). CI
builds the examples, checks the READMEs, and runs a dependency scan on every
push and pull request.
