(ns superfriends.graph.connect
  "Answer: the connector wrapper over agentspaces-connect-core (the Clojure
  library has no connector namespace yet, so this forty-line interop file stands
  in for a later `agentspaces.connect`). It reifies AssetProvider around the
  named queries and starts a ConnectorRuntime on the `data` space, publishing one
  AssetCard named `graph`."
  (:require [agentspaces.fleet :as fleet]
            [clojure.string :as str]
            [superfriends.graph.queries :as queries])
  (:import (ai.badmonkey.agentspaces.api.ad AssetCard)
           (ai.badmonkey.agentspaces.common.id GroupId PeerId)
           (ai.badmonkey.agentspaces.connect AssetProvider AssetProvider$QueryResult ConnectorRuntime)
           (ai.badmonkey.agentspaces.discovery DiscoveryService)
           (ai.badmonkey.agentspaces.identity PeerIdentity)
           (ai.badmonkey.agentspaces.peering.node GroupRuntime)
           (ai.badmonkey.agentspaces.superfriends.wire Hall)
           (java.time Duration Instant InstantSource)
           (java.util Map)))

(set! *warn-on-reflection* true)

(def asset Hall/ASSET_GRAPH)
(def uri "datascript://superfriends/graph")
(def description
  (str "The fleet's knowledge graph over the knowledge, signals, votes, orders, reports and inquiries"
       " spaces (DataScript). Named queries, selected by the 'q' parameter: "
       (str/join ", " queries/names) "."))
(def shape "rows: strings")
(def default-freshness (Duration/ofSeconds 5))   ; the queries are in-memory and cheap; a longer lease
                                                   ; would hand a repeat inquiry the empty answer of its predecessor

(defn card
  "The one AssetCard this peer publishes."
  ^AssetCard [^GroupId group ^PeerId issuer ^Instant now ^Duration freshness]
  (AssetCard. (str "aspace://" (.value group) "/asset/" asset) issuer group now (Duration/ofMinutes 15)
              asset uri description shape (str freshness) {} {}))

(defn provider
  "An AssetProvider answering the named queries from the conn's current db."
  ^AssetProvider [conn ^Duration freshness]
  (reify AssetProvider
    (describeAssets [_ group issuer now] [(card group issuer now freshness)])
    (query [_ requested parameters]
      (if (not= asset requested)
        (AssetProvider$QueryResult/failed (str "unknown asset '" requested "'"))
        (let [{:keys [rows error]} (queries/run @conn (into {} ^Map parameters))]
          (if error
            (AssetProvider$QueryResult/failed error)
            (AssetProvider$QueryResult/of (mapv #(java.util.Collections/unmodifiableMap ^Map %) rows))))))))

(defn start!
  "Starts the ConnectorRuntime over the system's `data` space. Returns the runtime
  (AutoCloseable). `opts`: :freshness (Duration, default 5 s), :name (default \"graph-connector\")."
  (^ConnectorRuntime [system conn] (start! system conn {}))
  (^ConnectorRuntime [system conn {:keys [freshness name] :or {freshness default-freshness name "graph-connector"}}]
   (let [^DiscoveryService discovery (or (:discovery system)
                                         (throw (ex-info "the graph peer needs discovery (:agents true)" {})))
         ^PeerIdentity identity (:identity system)
         ^GroupId group (.id ^GroupRuntime (:runtime system))
         runtime (ConnectorRuntime. (fleet/space system Hall/DATA) discovery identity name
                                    (provider conn freshness) group (InstantSource/system) freshness)]
     (.start runtime)
     runtime)))
