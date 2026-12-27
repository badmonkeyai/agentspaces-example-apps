import ai.badmonkey.agentspaces.groovy.console.NotebookCharts
import ai.badmonkey.agentspaces.groovy.console.MarkdownView
// This is an escaped snapshot. Reassemble and republish to show a new model revision.
def escape = { value -> MarkdownView.escape(String.valueOf(value)) }
// The lead sentence takes every number from the model's evaluation and the dataset's card.
def metrics = reportSummary.metrics
def kwh = { value -> escape(String.format(Locale.ROOT, '%.2f', value as double)) }
def scenarioRows = scenarios.collect { r -> "<tr><td>${escape(r.temperatureC)}</td><td>${escape(String.format(Locale.ROOT, '%.2f', r.predictedKwh))}</td></tr>" }.join('')
reportHtml = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>ScienceLab: from readings to a shared model</title>
<style>body{font:18px/1.6 system-ui;max-width:900px;margin:40px auto;padding:0 20px;color:#192e3c}table{border-collapse:collapse}td,th{padding:10px;border:1px solid #ccc}img{max-width:100%}pre{white-space:pre-wrap;overflow-wrap:anywhere}</style>
<h1>ScienceLab</h1>
<p><strong>Holdout RMSE ${kwh(metrics.rmseKwh)} kWh vs ${kwh(metrics.baselineRmseKwh)} kWh for the training-mean baseline (${escape(metrics.holdoutRows)} holdout rows, ${escape(metrics.trainingRows)} training).</strong> Data: ${escape(reportSummary.dataset)}.</p>
<p>The model fits ordinary least squares on temperature to the training rows and scores the later, untouched holdout rows; the baseline predicts the training mean for every holdout row. Four independent notebook peers ran the study: Groovy data, Clojure features, Clojure model, Groovy report.</p>
${NotebookCharts.html(reportChart)}
<table><tr><th>Temperature (C)</th><th>Predicted hourly energy (kWh)</th></tr>${scenarioRows}</table>
<details><summary>Evaluation and provenance</summary><pre>${escape(groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson(reportSummary)))}</pre></details>
<p>Results are a snapshot. The AppCard records its artifact hash and serving peer.</p></html>""".toString()
console.publishApp([name: 'science-lab-report', version: 'synthetic-v1', group: 'sciencelab', html: reportHtml])
