(ns superfriends.graph.dev
  "A seeded stand-in for the fleet, for a manual look at the analyst UI without the
  other peers: `clojure -M:dev` founds an observer on a free port, joins the graph
  peer from it with the UI server on SUPERFRIENDS_GRAPH_HTTP_PORT (default 7893),
  writes a few hall records into the observer's spaces (so the watch, the stream
  and every view have something to show), and stays up until Ctrl-C. Inquiries
  and approvals written from the UI land in the observer's spaces too; nothing
  answers them, which is the point of a stand-in."
  (:require [agentspaces.fleet :as afleet]
            [agentspaces.space :as space]
            [superfriends.graph.core :as core]
            [superfriends.graph.fleet :as fleet])
  (:import (ai.badmonkey.agentspaces.capabilities.vote VoteCapability$Ballot VoteCapability$Decision
                                                        VoteCapability$Proposal)
           (ai.badmonkey.agentspaces.superfriends.wire Dossier Entity EvidenceExpected Finding Hall Inquiry
                                                       PositionBook Ref Relation SentimentEstimate SentimentScore
                                                       ServiceDone Source Thesis)
           (java.net ServerSocket)
           (java.time Instant)))

(defn- free-port []
  (with-open [s (ServerSocket. 0)] (.getLocalPort s)))

(def ^:private t0 (Instant/parse "2026-10-01T10:00:00Z"))
(defn- at [minutes] (.plusSeconds t0 (* 60 minutes)))

(defn seed!
  "Writes one inquiry's worth of hall records into the observer's spaces."
  [observer]
  (let [id "INQ-SEED1" ticker "ACME"
        tags (fn [service] {"inquiry" id "ticker" ticker "service" service})
        w (fn [space-name record service] (space/write! (afleet/space observer space-name) record {:lease "30d" :tags (tags service)}))]
    (w Hall/INQUIRIES (Inquiry. id ticker "Is ACME Robotics a buy after the 10-K?" 360 "" "console" (at 0)) "console")
    (w Hall/KNOWLEDGE (EvidenceExpected. id ticker 3 ["filings" "x-search" "entity-lookup"]) "chair")
    (w Hall/KNOWLEDGE (Finding. id "filings" ticker "filing" "ACME Robotics reports record revenue growth in its 10-K"
                                [(Ref/ticker ticker) (Ref/company "ACME Robotics")]
                                [(Source/url "https://sec.example/acme-10k" "10-K")] 0.9 (at 5)) "filings")
    (w Hall/KNOWLEDGE (ServiceDone. id ticker "filings" 1 (at 6)) "filings")
    (w Hall/KNOWLEDGE (Finding. id "x-search" ticker "post" "Posts call ACME weak after the revenue miss"
                                [(Ref/ticker ticker)] [(Source/url "https://x.example/p/1" "post")] 0.4 (at 7)) "x-search")
    (w Hall/KNOWLEDGE (Finding. id "x-search" ticker "post" "Bullish posts on the ACME rally"
                                [(Ref/ticker ticker)] [(Source/url "https://x.example/p/2" "post")] 0.5 (at 8)) "x-search")
    (w Hall/SIGNALS (SentimentScore. id ticker "x-search" 0.2 40 (at 8)) "x-search")
    (w Hall/KNOWLEDGE (ServiceDone. id ticker "x-search" 2 (at 9)) "x-search")
    (w Hall/KNOWLEDGE (Entity. id "person" "Dana Vale" {"title" "CEO" "since" "2019"}
                               [(Source/url "https://sec.example/def14a" "proxy")] (at 10)) "entity-lookup")
    (w Hall/KNOWLEDGE (Entity. id "company" "ACME Robotics" {"hq" "Austin" "founded" "2011"}
                               [(Source/url "https://acme.example/about" "about")] (at 10)) "entity-lookup")
    (w Hall/KNOWLEDGE (Relation. id "entity-lookup" (Ref/company "ACME Robotics") "ceo" (Ref/person "Dana Vale")
                                 [(Source/url "https://sec.example/def14a" "proxy")] 0.95 (at 10)) "entity-lookup")
    (w Hall/KNOWLEDGE (Relation. id "entity-lookup" (Ref/person "Dana Vale") "board-of" (Ref/company "Zeta Corp")
                                 [(Source/url "https://news.example/zeta" "news")] 0.7 (at 10)) "entity-lookup")
    (w Hall/KNOWLEDGE (Relation. id "entity-lookup" (Ref/company "ACME Robotics") "headquartered-in" (Ref/place "Austin")
                                 [(Source/url "https://acme.example/about" "about")] 0.9 (at 10)) "entity-lookup")
    (w Hall/KNOWLEDGE (ServiceDone. id ticker "entity-lookup" 0 (at 11)) "entity-lookup")
    (w Hall/KNOWLEDGE (SentimentEstimate. id ticker 0.21 8 (at 12)) "chair")
    (w Hall/VOTES (VoteCapability$Proposal. (str "position:" id) (str "ticker=" ticker ";inquiry=" id ";findings=3;sentiment=0.21")
                                            ["buy" "sell" "hold"] 3) "chair")
    (w Hall/KNOWLEDGE (Thesis. id ticker "analyst-gpt" "buy" "Record revenue growth outweighs the chatter." 0.8
                               ["https://sec.example/acme-10k"] (at 14)) "analyst-gpt")
    (w Hall/KNOWLEDGE (Thesis. id ticker "analyst-claude" "buy" "Fundamentals improving; sentiment mildly positive." 0.7 [] (at 14)) "analyst-claude")
    (w Hall/KNOWLEDGE (Thesis. id ticker "analyst-grok" "hold" "Mixed social signal; wait for the next print." 0.5 [] (at 14)) "analyst-grok")
    (w Hall/VOTES (VoteCapability$Ballot. (str "position:" id) "buy" "analyst-gpt") "analyst-gpt")
    (w Hall/VOTES (VoteCapability$Ballot. (str "position:" id) "buy" "analyst-claude") "analyst-claude")
    (w Hall/VOTES (VoteCapability$Ballot. (str "position:" id) "hold" "analyst-grok") "analyst-grok")
    (w Hall/VOTES (VoteCapability$Decision. (str "position:" id) "buy" {"buy" 2 "hold" 1 "sell" 0}) "vote")
    (w Hall/ORDERS (PositionBook. ticker 100 1 12345.0 id "executor-gpt") "chair")
    (w Hall/REPORTS (Dossier. id ticker (str "# ACME dossier\n\n## Summary\nThe hall leans **buy**.\n\n## Evidence\n"
                                            "- Record revenue growth ([10-K](https://sec.example/acme-10k))\n"
                                            "- Mixed posts\n\n## Decision\nbuy 2, hold 1, sell 0\n")
                              ["k-1" "k-2"] "claude" (at 20)) "report")))

(defn -main [& _]
  (let [observer-port (free-port)
        observer (afleet/start (-> (fleet/config {:bind (str "127.0.0.1:" observer-port) :seeds []})
                                   (assoc-in [:group :agent] "observer")))
        peer (core/start {:bind (str "127.0.0.1:" (free-port)) :seeds [(str "127.0.0.1:" observer-port)]})]
    (seed! observer)
    (println (str "superfriends graph dev: observer on 127.0.0.1:" observer-port ", seeded; analyst UI at http://"
                  (superfriends.graph.web/configured-bind) ":" (get-in peer [:web :port]) "/ (Ctrl-C to stop)"))
    (.addShutdownHook (Runtime/getRuntime) (Thread. ^Runnable (fn [] (core/stop! peer) (afleet/stop! observer))))
    @(promise)))
