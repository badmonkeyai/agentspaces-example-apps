import ai.badmonkey.agentspaces.groovy.console.NotebookCharts
// Show why the quality filter matters: 999 is an injected sensor fault, not a hot building.
NotebookCharts.plot('line', 'Raw temperature: six injected sensor faults (C)',
    readings.collect { it.hour() }, readings.collect { it.temperature() })
