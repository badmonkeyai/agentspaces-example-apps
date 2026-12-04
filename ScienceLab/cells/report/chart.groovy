import ai.badmonkey.agentspaces.groovy.console.NotebookCharts
reportChart = NotebookCharts.plot('bar', 'Remote model: synthetic hourly energy (kWh)',
    scenarios.collect { "${it.temperatureC} C".toString() }, scenarios.collect { it.predictedKwh })
reportChart.renderer = 'xchart'
reportChart
