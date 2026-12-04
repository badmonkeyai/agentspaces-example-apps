import ai.badmonkey.agentspaces.groovy.console.NotebookCharts
import ai.badmonkey.agentspaces.groovy.console.MarkdownView
// This is an escaped snapshot. Reassemble and republish to show a new model revision.
def escape = { value -> MarkdownView.escape(String.valueOf(value)) }
def scenarioRows = scenarios.collect { r -> "<tr><td>${escape(r.temperatureC)}</td><td>${escape(String.format(Locale.ROOT, '%.2f', r.predictedKwh))}</td></tr>" }.join('')
reportHtml = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>ScienceLab: from readings to a shared model</title>
<style>body{font:18px/1.6 system-ui;max-width:900px;margin:40px auto;padding:0 20px;color:#192e3c}table{border-collapse:collapse}td,th{padding:10px;border:1px solid #ccc}img{max-width:100%}pre{white-space:pre-wrap;overflow-wrap:anywhere}</style>
<h1>ScienceLab</h1><p>Four independent notebook peers: Groovy data, Clojure features, Clojure model, Groovy report.</p>
<p>Synthetic building-energy study, seed 42. The model uses a chronological holdout and a training-mean baseline. This demonstrates the workflow; it does not establish a useful real-world energy forecast.</p>
${NotebookCharts.html(reportChart)}
<table><tr><th>Temperature (C)</th><th>Predicted hourly energy (kWh)</th></tr>${scenarioRows}</table>
<h2>Evaluation and provenance</h2><pre>${escape(groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson(reportSummary)))}</pre>
<p>Results are a snapshot. The AppCard records its artifact hash and serving peer.</p></html>""".toString()
console.publishApp([name: 'science-lab-report', version: 'synthetic-v1', group: 'sciencelab', html: reportHtml])
