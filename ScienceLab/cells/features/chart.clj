(import '(ai.badmonkey.agentspaces.groovy.console NotebookCharts))
(NotebookCharts/plot "scatter" "Valid readings: temperature (C) vs hourly energy (kWh)"
  (mapv #(.temperature %) features) (mapv #(.energy %) features))
