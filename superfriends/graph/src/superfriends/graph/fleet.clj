(ns superfriends.graph.fleet
  "Join: one `fleet/start` into the superfriends group with the twelve hall spaces,
  no agents bound, no AgentCard; discovery on (`:agents true`, `:advertise true`)
  so the connector can publish its AssetCard. The persistent data trees are on
  (`:pdt`, ref space `pdt`), so the graph's database lives on the db ref
  `graph` (PDT 2 phase 2, P2-D-07). Reads SUPERFRIENDS_BIND and
  SUPERFRIENDS_SEEDS (environment first, then system properties)."
  (:require [agentspaces.fleet :as fleet]
            [clojure.string :as str])
  (:import (ai.badmonkey.agentspaces.superfriends.wire Hall)))

(set! *warn-on-reflection* true)

(def default-bind "127.0.0.1:7806")
(def default-seeds "127.0.0.1:7801")
(def settle "200ms")
(def tick "250ms")

(def ref-space
  "The ref space of the graph's db ref. The hall's `data` space carries the asset
  queries and stays a plain space, since the fleet builds the ref space apart
  from the group's spaces."
  "pdt")

(defn setting
  "An environment variable, else the system property of the same (lower-cased, dotted) name, else the default."
  [env-name default]
  (let [prop (-> env-name str/lower-case (str/replace "_" "."))]
    (or (not-empty (System/getenv env-name))
        (not-empty (System/getProperty prop))
        default)))

(defn spaces
  "The twelve hall spaces, in Hall.SPACES order, with the 200 ms settle; tasks is AUCTION
  (the services bid for it), every other space LEASE_RACE."
  []
  (mapv (fn [n] (cond-> {:name n :settle settle}
                  (= n Hall/TASKS) (assoc :strategy :auction :settle "1000ms")))
        Hall/SPACES))

(defn config
  "The fleet/start config map for the graph peer. `opts` may override :bind, :seeds
  (an empty vector makes this peer the first member, as a test observer is), :tick,
  and :store, the node store of the persistent trees (`{:kind :memory}` by
  default; `{:kind :pack :path ..}` keeps the database across restarts)."
  ([] (config {}))
  ([{:keys [bind seeds store] :as opts}]
   (let [bind (or bind (setting "SUPERFRIENDS_BIND" default-bind))
         seeds (or seeds (->> (str/split (setting "SUPERFRIENDS_SEEDS" default-seeds) #",")
                              (map str/trim) (remove str/blank?) vec))]
     {:bind bind
      :tick (or (:tick opts) tick)
      :agents true
      :content {:store {:backends [:memory]}}
      ;; a version is kept 30 days, so a graph restarted after its head lapsed continues from it
      ;; one writer: a take that finds no head gives up after a second, so the first head lands at once
      :pdt {:space ref-space :store (or store {:kind :memory}) :retain {:versions 64 :age "720h"}
            :take {:lease "30s" :timeout "1s" :retries 3}}
      :group {:name Hall/GROUP
              :founding Hall/FOUNDING
              :seeds seeds
              :advertise true
              :agent "graph"
              :spaces (spaces)}})))

(defn join!
  "Starts the peer and returns the agentspaces.fleet system map."
  ([] (join! {}))
  ([opts] (fleet/start (config opts))))

(defn leave! [system] (fleet/stop! system))
