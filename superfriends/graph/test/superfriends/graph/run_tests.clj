(ns superfriends.graph.run-tests
  "Runs the suite and exits nonzero on failure: `clojure -M:test`."
  (:require [clojure.test :as t]
            [superfriends.graph.db-test]
            [superfriends.graph.integration-test]
            [superfriends.graph.web-test]))

(defn -main [& _]
  (let [result (t/run-tests 'superfriends.graph.db-test
                            'superfriends.graph.integration-test
                            'superfriends.graph.web-test)]
    (shutdown-agents)
    (System/exit (if (and (zero? (:fail result)) (zero? (:error result))) 0 1))))
