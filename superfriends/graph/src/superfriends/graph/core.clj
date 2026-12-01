(ns superfriends.graph.core
  "The graph peer: join, open the database on its db ref, watch, answer, and
  serve the analyst UI. `clojure -M -m superfriends.graph.core`."
  (:require [agentspaces.datascript :as pdt-ds]
            [superfriends.graph.connect :as connect]
            [superfriends.graph.db :as db]
            [superfriends.graph.fleet :as fleet]
            [superfriends.graph.watch :as watch]
            [superfriends.graph.web :as web])
  (:gen-class))

(set! *warn-on-reflection* true)

(defn start
  "Starts everything and returns {:system :conn :watch :connector :web}. `opts`
  take :bind, :seeds, :tick, :freshness, :http-port (default
  SUPERFRIENDS_GRAPH_HTTP_PORT, 7893; 0 leaves the UI server off, :web nil),
  :store (the node store, see `fleet/config`), and :await-head (how long the
  open waits for the db ref's head, \"5s\" by default). The watch's replay then
  reconciles: it transacts only the entries the database lacks."
  ([] (start {}))
  ([opts]
   (let [system (fleet/join! opts)
         conn (db/open-conn system fleet/ref-space (or (:await-head opts) "5s"))
         watching (watch/watch! system conn)
         connector (connect/start! system conn (select-keys opts [:freshness]))
         web (web/start! {:system system :conn conn :port (:http-port opts)})]
     {:system system :conn conn :watch watching :connector connector :web web})))

(defn stop! [{:keys [system conn watch connector web]}]
  (when web (try (web/stop! web) (catch Exception _)))
  (when connector (try (.close ^java.lang.AutoCloseable connector) (catch Exception _)))
  (when watch (watch/unwatch! watch))
  (when conn (pdt-ds/close! conn))
  (when system (fleet/leave! system)))

(defn -main [& _]
  ;; the database persists under SUPERFRIENDS_GRAPH_STORE, by default ~/.agentspaces/pdt/superfriends
  (let [path (not-empty (fleet/setting "SUPERFRIENDS_GRAPH_STORE" ""))
        peer (start {:store (cond-> {:kind :pack} path (assoc :path path))})
        {:keys [system watch web]} peer]
    (println (str "superfriends graph: joined " (:name (:group (:config system)))
                  " at " (:bind (:config system))
                  ", reconciled " (:replayed watch) " entries from the spaces, serving asset '" connect/asset
                  "' on the data space"
                  (if web
                    (str ", analyst UI on http://" (web/configured-bind) ":" (:port web) "/")
                    ", analyst UI off")))
    (.addShutdownHook (Runtime/getRuntime) (Thread. ^Runnable (fn [] (stop! peer))))
    @(promise)))
