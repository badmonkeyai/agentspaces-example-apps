(import '(ai.badmonkey.agentspaces.groovy.console NotebookCharts))
;; Both errors use the untouched chronological holdout and the same kWh units.
(NotebookCharts/plot "bar" "Holdout RMSE (kWh): lower is better"
  ["Training-mean baseline" "Temperature OLS"]
  [(get metrics "baselineRmseKwh") (get metrics "rmseKwh")])
