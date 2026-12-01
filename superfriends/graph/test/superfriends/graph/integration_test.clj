(ns superfriends.graph.integration-test
  "The peer end to end: an observer founds the superfriends group on a free port,
  the graph peer joins from it, the observer writes knowledge and asks the graph
  asset through DataQueryClient over its own data space."
  (:require [clojure.test :refer [deftest is testing]]
            [datascript.core :as d]
            [agentspaces.datascript :as pdt-ds]
            [agentspaces.fleet :as afleet]
            [agentspaces.space :as space]
            [superfriends.graph.core :as core]
            [superfriends.graph.fleet :as fleet])
  (:import (ai.badmonkey.agentspaces.agent.pdt PRef)
           (ai.badmonkey.agentspaces.api.ad AssetCard)
           (ai.badmonkey.agentspaces.api.space Matchers Space Space$Entry Template)
           (ai.badmonkey.agentspaces.connect DataQueryClient)
           (ai.badmonkey.agentspaces.discovery DiscoveryService)
           (ai.badmonkey.agentspaces.superfriends.wire Finding Hall Ref Relation Source)
           (java.net ServerSocket)
           (java.nio.file Files)
           (java.time Duration Instant)
           (java.util.function Predicate)))

(defn- free-port []
  (with-open [socket (ServerSocket. 0)]
    (.getLocalPort socket)))

(defn- await-truthy [timeout-ms f]
  (let [deadline (+ (System/nanoTime) (* timeout-ms 1000000))]
    (loop []
      (or (f)
          (when (< (System/nanoTime) deadline)
            (Thread/sleep 200)
            (recur))))))

(defn- fetch-rows [^DataQueryClient client params]
  (let [fetched (.fetch client Hall/ASSET_GRAPH params (Duration/ofSeconds 10))]
    (when (.isPresent fetched)
      (let [result (.result (.get fetched))]
        (is (nil? (.error result)) (str "graph answered an error: " (.error result)))
        (mapv #(into {} %) (.rows result))))))

(deftest the-graph-peer-answers-the-observer-over-the-data-space
  (let [observer-port (free-port)
        graph-port (free-port)
        tags {"inquiry" "INQ-9" "ticker" "ACME" "service" "filings"}
        observer (afleet/start (-> (fleet/config {:bind (str "127.0.0.1:" observer-port) :seeds []})
                                   (assoc-in [:group :agent] "observer")))
        peer (core/start {:bind (str "127.0.0.1:" graph-port)
                          :seeds [(str "127.0.0.1:" observer-port)]
                          :freshness (Duration/ofSeconds 1)
                          :http-port 0})
        knowledge (afleet/space observer Hall/KNOWLEDGE)
        client (DataQueryClient. (afleet/space observer Hall/DATA) "observer")]
    (try
      (testing "the graph's AssetCard reaches the observer"
        (is (await-truthy 15000
                          #(seq (.find ^DiscoveryService (:discovery observer) AssetCard
                                       (reify Predicate (test [_ c] (= Hall/ASSET_GRAPH (.asset ^AssetCard c)))))))))

      (space/write! knowledge
                    (Finding. "INQ-9" "filings" "ACME" "filing" "ACME Robotics files its 10-K"
                              [(Ref/ticker "ACME") (Ref/company "ACME Robotics")]
                              [(Source/url "https://sec.example/acme-10k" "10-K")] 0.9
                              (Instant/parse "2026-10-01T10:00:00Z"))
                    {:lease "30d" :tags tags})
      (space/write! knowledge
                    (Relation. "INQ-9" "filings" (Ref/company "ACME Robotics") "ceo" (Ref/person "Dana Vale")
                               [(Source/url "https://sec.example/def14a" "proxy")] 0.95
                               (Instant/parse "2026-10-01T10:00:00Z"))
                    {:lease "30d" :tags tags})
      (space/write! knowledge
                    (Finding. "INQ-9" "x-search" "ACME" "post" "A post that will lapse"
                              [(Ref/ticker "ACME")] [(Source/url "https://x.example/p/9" "post")] 0.3
                              (Instant/parse "2026-10-01T11:00:00Z"))
                    {:lease "6s" :tags tags})
      ;; let the writes replicate to the graph peer before the first question
      (Thread/sleep 1500)

      (testing "coverage for the ticker lists both services"
        (let [expected [{"service" "filings" "findings" "1" "newest" "2026-10-01T10:00:00Z" "oldest" "2026-10-01T10:00:00Z"}
                        {"service" "x-search" "findings" "1" "newest" "2026-10-01T11:00:00Z" "oldest" "2026-10-01T11:00:00Z"}]]
          ;; the asset's freshness is 1 s in this test, so a too-early (cached) answer lapses quickly
          (is (await-truthy 3000 #(= expected (fetch-rows client {"q" "coverage" "ticker" "ACME"}))))))

      (testing "neighbors of the ticker at depth 2 reach the CEO through the company"
        (let [rows (fetch-rows client {"q" "neighbors" "kind" "ticker" "name" "ACME" "depth" "2"})]
          (is (= [{"subject" "company:ACME Robotics" "predicate" "ceo" "object" "person:Dana Vale"
                   "confidence" "0.95" "source" "https://sec.example/def14a"}
                  {"subject" "company:ACME Robotics" "predicate" "ticker" "object" "ticker:ACME"
                   "confidence" "1.0" "source" "graph:derived"}]
                 rows))))

      (testing "the short-leased finding expires and coverage drops it"
        (is (await-truthy 20000
                          (fn []
                            (let [rows (fetch-rows client {"q" "coverage" "ticker" "ACME"
                                                           "since" (str (System/currentTimeMillis))})]
                              (= [{"service" "filings" "findings" "1" "newest" "2026-10-01T10:00:00Z"
                                   "oldest" "2026-10-01T10:00:00Z"}]
                                 rows))))))
      (finally
        (core/stop! peer)
        (afleet/stop! observer)))))

(defn- heads [system name]
  (mapv #(.value ^Space$Entry %)
        (.readAllEntries ^Space (:pdt-space system)
                         (.whereTag (Template/of PRef) PRef/NAME_TAG (Matchers/eq name)) 64)))

(defn- finding-texts [peer]
  (set (d/q '[:find [?t ...] :where [?f :finding/text ?t]] @(:conn peer))))

(deftest the-graph-restarts-from-its-ref-without-a-replay
  ;; PDT 2 phase 2, P2-D-07 (srad/agentspaces-pdt2.md §3.1): the database lives on the db ref
  ;; graph, so a restarted graph peer reads it back from its pack store and the replay that
  ;; follows transacts nothing the database already holds
  (let [observer-port (free-port)
        store {:kind :pack :path (str (Files/createTempDirectory "sf-graph" (make-array java.nio.file.attribute.FileAttribute 0)))}
        tags {"inquiry" "INQ-7" "ticker" "ACME" "service" "filings"}
        observer (afleet/start (-> (fleet/config {:bind (str "127.0.0.1:" observer-port) :seeds []})
                                   (assoc-in [:group :agent] "observer")))
        start (fn [] (core/start {:bind (str "127.0.0.1:" (free-port)) :seeds [(str "127.0.0.1:" observer-port)]
                                  :http-port 0 :store store :await-head "20s"}))
        knowledge (afleet/space observer Hall/KNOWLEDGE)]
    (try
      (let [first-peer (start)]
        (try
          (is (= 0 (:replayed (:watch first-peer))) "a new group holds nothing to replay")
          (space/write! knowledge
                        (Finding. "INQ-7" "filings" "ACME" "filing" "ACME Robotics files its 10-Q"
                                  [(Ref/ticker "ACME")] [(Source/url "https://sec.example/acme-10q" "10-Q")] 0.8
                                  (Instant/parse "2026-11-01T10:00:00Z"))
                        {:lease "30d" :tags tags})
          (is (await-truthy 20000 #(contains? (finding-texts first-peer) "ACME Robotics files its 10-Q")))
          ;; the conn's database shows a transaction before its listener has written the head
          (is (await-truthy 20000 #(let [root (:root (pdt-ds/stats (:conn first-peer)))]
                                     (some #{root} (map (fn [^PRef h] (.root h)) (heads observer "graph")))))
              "the observer holds the graph's newest head")
          (finally (core/stop! first-peer))))
      (let [again (start)]
        (try
          (is (contains? (finding-texts again) "ACME Robotics files its 10-Q")
              "the finding is in the database the restarted peer read from its ref")
          (is (= 0 (:replayed (:watch again))) "the replay reconciles and transacts nothing")
          (finally (core/stop! again))))
      (finally
        (afleet/stop! observer)))))
