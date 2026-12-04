# ScienceLab

A four-notebook data science project for **agentspaces-groovy-console**: two Groovy notebooks and two Clojure notebooks cooperate as independent AgentSpaces peers.

The question is simple: **can temperature explain a building’s hourly energy use?** Follow the whole experiment from raw readings and quality checks to a chronological model evaluation, remote prediction and a published report. The data is deterministic and synthetic; no API keys, downloads or external data services are involved.

| Run order | Notebook | Language | Owns and publishes |
|---|---|---|---|
| 1 | [Data desk](01-data.agconsole.json) | Groovy | 120 seeded readings, DuckDB quality audit, raw chart and `science-readings` AssetCard |
| 2 | [Feature bench](02-features.agconsole.json) | Clojure | Remote dataset query, quality filtering, chronological split, scatter chart and `science-features` AssetCard |
| 3 | [Model bench](03-model.agconsole.json) | Clojure | Visible ordinary least squares, holdout/baseline RMSE, residual records and `science-energy-ols` ModelCard |
| 4 | [Report desk](04-report.agconsole.json) | Groovy | Provider discovery, remote model requests, XChart scenarios and an HTML report AppCard |

## Run it

Use the current **0.8.0-SNAPSHOT agentspaces-groovy-console** with Clojure cells and notebook publications. This is a notebook project, so it uses the console’s existing runtime and dependencies rather than another Maven application or notebook engine. JDK 25 is the supported workspace runtime.

From the sibling `agentspaces-groovy` checkout, build the console if necessary:

```sh
mvn -B -ntp package -DskipTests
```

Then, from `ScienceLab`:

```sh
./run.sh
```

This opens `project.json` with all four tabs. The existing project loader allocates free loopback ports and rewrites the seed addresses for this session. It executes nothing until you press **Run notebook**. Run Data, Features, Model and Report in that order. Leave each Publish cell active while its downstream notebooks use it. The model and dataset services run in their owning notebook workers; neither variables nor trained state leak between tabs.

If the console checkout is elsewhere:

```sh
SCIENCELAB_CONSOLE_DIR=/path/to/agentspaces-groovy/console ./run.sh
```

You can also open the four `.agconsole.json` files directly from the console. Their YAML files use ports **7921–7924**, with the Data peer as the initial seed. These fixed YAML addresses apply when opening individual notebooks; the project loader allocates free ports automatically. The group/founding text match across all four peers. This is unencrypted, open-admission **loopback development** configuration. If a port is occupied, change the bind address in Configure peer and update the other notebooks’ seed address when changing Data’s port. Use a separate group/founding value for a second simultaneous suite.

After Report publishes, open the URL in the Publish result. The AppCard serves a self-contained snapshot on an allocated loopback port. Stop Publish or close the tab to close the server. Reassemble and republish to show later results.

## What to explore

1. **Cells and languages.** Markdown explains each stage. Code returns structured objects and charts into Result/Objects. Shift+Enter runs and advances. The two Clojure notebooks use one small Groovy setup cell for shared record declarations, following the existing console pattern; all their analysis and publication cells are Clojure.
2. **Data tools.** Groovy generates the fixture and audits it with the console’s bundled DuckDB JDBC driver. Clojure uses `filterv`, `mapv`, `sort-by`, `frequencies` and reductions to prepare and analyze rows. Charts use the existing NotebookCharts API; Report selects its bundled XChart renderer.
3. **Shared spaces.** Browse `raw`, `features` and `evaluation` to inspect typed readings, prepared rows and every holdout residual. These inspectable records have 20-minute leases. The consumers query the advertised frozen datasets, so they do not depend on partial replication of the browse view.
4. **Discoverable services.** Find AssetCards, ModelCard and AppCard in Fleet → Cards. Space Details → Publications shows the owning cell, revision and managed lifecycle. The AssetCard protocol is the console’s existing typed DatasetQuery/DatasetReply contract; it is deliberately not labelled as the separate standard DataQuery protocol.
5. **Correlated requests.** Each query/prediction has a fresh request ID. Report has no coefficients; it calls the Clojure model through its advertised typed endpoint and revision routing tag. A dataset revision check prevents silently combining freshly prepared features with an old fit.
6. **Exports and collaboration.** Print/export all notebooks as one HTML presentation, or export the project ZIP. Share/Join share and Follow author demonstrate source collaboration. Source synchronization and the data-group connection are separate; receiving source never evaluates it. Variables are local, and Clojure vars appear through cell results rather than the Groovy Variables snapshot.
7. **Recovery and iteration.** Stop a Publish cell and observe the failed request or expired advertisement. Sibling workers survive a tab’s force-stop. Rerun Data → Features → Model → Report after a source/data change; each publication captures a snapshot. Reset Context requires rerunning setup and preparation. Rerunning Model training replaces its browsable evaluation rows instead of appending duplicates.

## The experiment

Seed **42** produces 120 hourly temperature/energy readings. Six readings carry a labelled sensor fault and 999°C. Quality checks reject them, leaving **114** records. The fixed boundary at hour 80 gives **76 training** and **38 holdout** records. The split precedes fitting; the holdout contributes no fitted coefficient or baseline statistic.

The model is ordinary least squares, with the complete fitting calculation visible in the Clojure cell. Its baseline always predicts the training mean. Both RMSE values use the same untouched holdout and kWh units. The remote service accepts temperature only; observed energy remains a target. Inputs outside −20°C to 60°C, or non-finite inputs, return `outside-domain` rather than a usable prediction. Clients must inspect that status.

The checked fixture measures **1.79 kWh** holdout RMSE versus **10.03 kWh** for the training-mean baseline. The relationship is deliberately built into the synthetic generator. A good score demonstrates the implementation, not generalization to real buildings, seasonality or causal effects. The three scenario predictions are illustrations, not prediction intervals or calibrated uncertainty estimates. Report includes evaluation metrics, provider issuers, request IDs and dataset revision provenance.

## Verify without a desktop

```sh
./run.sh --check
```

This runs the actual saved notebook sources through the existing `NotebookServer` and four `IsolatedSession` worker JVMs over real TCP. It allocates temporary ports, checks dataset/split counts, baseline comparison, remote inference, invalid-input status, evaluation replacement and rejection of a changed feature revision. All providers/workers close in `finally`.

Outputs are `target/verification.json` and `target/science-lab-report.html`. The latter captures the report actually fetched from the AppCard’s local server. To keep the project’s services running without the editor, use:

```sh
./run.sh --serve
```

This uses the console’s existing `--serve-project` command and declared upstream prerequisites. Ctrl+C closes the services.

## Edit and rebuild notebooks

`cells/` contains the readable Groovy and Clojure cell sources. `tools/build_notebooks.py` packages them into the console’s existing version-1 document and project formats, with stable cell IDs. It adds no notebook runtime or alternate execution path.

```sh
python3 tools/build_notebooks.py
```

`project.json` embeds those documents and configurations so the console opens the four-tab tour as a project. Regenerate after editing cells, notebook narration or peer settings in the builder. Interactive console edits can instead be saved/exported as a new project; the generator remains the source for this checked-in edition.

ScienceLab follows the console’s existing [market notebooks](../../agentspaces-groovy/examples/market/), [Clojure recipes](../../agentspaces-groovy/examples/recipes/clojure/) and [notebook publications](../../agentspaces-groovy/docs/console-publications.md). Those links work in this multi-repository workspace; for an independent checkout use the corresponding paths in `badmonkeyai/agentspaces-groovy`.

Copyright 2026 Bad Monkey, Inc. Apache-2.0; see the example-apps [LICENSE](../LICENSE). The console’s bundled dependencies retain their upstream licences.
