(ns superfriends.graph.db-test
  "The DataScript side alone: transact wire records, run the named queries."
  (:require [clojure.test :refer [deftest is testing]]
            [superfriends.graph.db :as db]
            [superfriends.graph.queries :as q])
  (:import (ai.badmonkey.agentspaces.superfriends.wire Entity Finding Ref Relation Source Thesis)
           (java.time Instant)))

(def t0 (Instant/parse "2026-10-01T10:00:00Z"))
(def t1 (Instant/parse "2026-10-01T11:00:00Z"))
(def t2 (Instant/parse "2026-10-01T12:00:00Z"))

(defn- meta-of [id] {:entry-id id :issuer "peer/agent" :tags {"inquiry" "INQ-1" "ticker" "ACME"} :seen t0})

(defn- seeded-conn []
  (let [conn (db/create-conn)]
    (db/transact-entry! conn
                        (Finding. "INQ-1" "filings" "ACME" "filing" "ACME Robotics reports record revenue growth"
                                  [(Ref/ticker "ACME") (Ref/company "ACME Robotics")]
                                  [(Source/url "https://sec.example/acme-10k" "10-K")] 0.9 t0)
                        (meta-of "f-1"))
    (db/transact-entry! conn
                        (Finding. "INQ-1" "x-search" "ACME" "post" "Posts call ACME weak after the revenue miss"
                                  [(Ref/ticker "ACME")] [(Source/url "https://x.example/p/1" "post")] 0.4 t2)
                        (meta-of "f-2"))
    (db/transact-entry! conn
                        (Finding. "INQ-1" "x-search" "ACME" "post" "Bullish posts on the ACME rally"
                                  [(Ref/ticker "ACME")] [(Source/url "https://x.example/p/2" "post")] 0.5 t1)
                        (meta-of "f-3"))
    (db/transact-entry! conn
                        (Entity. "INQ-1" "person" "Dana Vale" {"title" "CEO" "since" "2019"}
                                 [(Source/url "https://sec.example/def14a" "proxy")] t1)
                        (meta-of "e-1"))
    (db/transact-entry! conn
                        (Relation. "INQ-1" "entity-lookup" (Ref/company "ACME Robotics") "ceo" (Ref/person "Dana Vale")
                                   [(Source/url "https://sec.example/def14a" "proxy")] 0.95 t1)
                        (meta-of "r-1"))
    (db/transact-entry! conn
                        (Relation. "INQ-1" "entity-lookup" (Ref/person "Dana Vale") "board-of" (Ref/company "Zeta Corp")
                                   [(Source/url "https://news.example/zeta" "news")] 0.7 t1)
                        (meta-of "r-2"))
    (db/transact-entry! conn
                        (Thesis. "INQ-1" "ACME" "analyst-gpt" "buy" "revenue growth" 0.8 ["https://sec.example/acme-10k"] t2)
                        (meta-of "t-1"))
    (db/transact-entry! conn
                        (Thesis. "INQ-1" "ACME" "analyst-grok" "sell" "weak posts" 0.6 [] t2)
                        (meta-of "t-2"))
    conn))

(deftest facts-of-an-entity
  (let [rows (q/facts @(seeded-conn) {"kind" "person" "name" "Dana Vale"})]
    (is (= [{"attribute" "since" "value" "2019" "source" "https://sec.example/def14a" "asOf" (str t1)}
            {"attribute" "title" "value" "CEO" "source" "https://sec.example/def14a" "asOf" (str t1)}]
           rows))
    (is (= [] (q/facts @(seeded-conn) {"kind" "person" "name" "Nobody"})))))

(deftest neighbors-with-depth
  (let [db @(seeded-conn)]
    (testing "depth 1 from the company: the ceo edge and the derived ticker edge"
      (is (= [{"subject" "company:ACME Robotics" "predicate" "ceo" "object" "person:Dana Vale"
               "confidence" "0.95" "source" "https://sec.example/def14a"}
              {"subject" "company:ACME Robotics" "predicate" "ticker" "object" "ticker:ACME"
               "confidence" "1.0" "source" db/derived-source}]
             (q/neighbors db {"kind" "company" "name" "ACME Robotics"})))
      (is (= ["ceo"] (mapv #(get % "predicate")
                           (q/neighbors db {"kind" "company" "name" "ACME Robotics" "predicate" "ceo"})))))
    (testing "depth 2 reaches the second company"
      (is (= ["company:ACME Robotics" "company:ACME Robotics" "person:Dana Vale"]
             (mapv #(get % "subject") (q/neighbors db {"kind" "company" "name" "ACME Robotics" "depth" "2"})))))
    (testing "the ticker reaches its company through the derived edge, and the CEO at depth 2"
      (is (= ["ticker"] (mapv #(get % "predicate") (q/neighbors db {"kind" "ticker" "name" "ACME"}))))
      (is (= ["ceo" "ticker"] (mapv #(get % "predicate") (q/neighbors db {"kind" "ticker" "name" "ACME" "depth" "2"}))))
      (is (= [{"step" "1" "subject" "company:ACME Robotics" "predicate" "ticker" "object" "ticker:ACME"}]
             (q/path db {"from" "ticker:ACME" "to" "company:ACME Robotics"}))))))

(deftest path-by-bfs
  (let [db @(seeded-conn)]
    (is (= [{"step" "1" "subject" "company:ACME Robotics" "predicate" "ceo" "object" "person:Dana Vale"}
            {"step" "2" "subject" "person:Dana Vale" "predicate" "board-of" "object" "company:Zeta Corp"}]
           (q/path db {"from" "company:ACME Robotics" "to" "company:Zeta Corp"})))
    (is (= [] (q/path db {"from" "company:ACME Robotics" "to" "company:Zeta Corp" "maxDepth" "1"})))
    (is (= [] (q/path db {"from" "company:ACME Robotics" "to" "company:Nowhere"})))))

(deftest timeline-in-time-order
  (let [db @(seeded-conn)
        rows (q/timeline db {"ticker" "ACME"})]
    (is (= ["filing" "post" "post" "thesis" "thesis"] (mapv #(get % "kind") rows)))
    (is (= [(str t0) (str t1) (str t2) (str t2) (str t2)] (mapv #(get % "asOf") rows)))
    (is (= "https://sec.example/acme-10k" (get (first rows) "source")))
    (is (= "filings" (get (first rows) "service")))
    (is (= 4 (count (q/timeline db {"ticker" "ACME" "since" (str t1)}))))
    (is (= [] (q/timeline db {"ticker" "NOPE"})))))

(deftest coverage-per-service
  (let [db @(seeded-conn)]
    (is (= [{"service" "filings" "findings" "1" "newest" (str t0) "oldest" (str t0)}
            {"service" "x-search" "findings" "2" "newest" (str t2) "oldest" (str t1)}]
           (q/coverage db {"ticker" "ACME"})))
    (is (= (q/coverage db {"ticker" "ACME"}) (q/coverage db {"inquiryId" "INQ-1"})))
    (is (= [] (q/coverage db {"ticker" "NOPE"})))))

(deftest contradictions-between-theses-and-findings
  (let [rows (q/contradictions @(seeded-conn) {"ticker" "ACME"})
        thesis-row (first (filter #(re-find #"position" (get % "subject")) rows))
        finding-row (first (filter #(re-find #" post$" (get % "subject")) rows))]
    (is (= {"subject" "ticker:ACME position (inquiry INQ-1)" "a" "analyst-gpt: buy" "b" "analyst-grok: sell"
            "sourceA" "t-1" "sourceB" "t-2"}
           thesis-row))
    (is (= {"subject" "ticker:ACME post"
            "a" "Bullish posts on the ACME rally" "b" "Posts call ACME weak after the revenue miss"
            "sourceA" "https://x.example/p/2" "sourceB" "https://x.example/p/1"}
           finding-row))
    (is (= 2 (count rows)))))

(deftest expiry-retracts-and-replay-is-idempotent
  (let [conn (seeded-conn)]
    (is (false? (db/transact-entry! conn
                                    (Thesis. "INQ-1" "ACME" "analyst-gpt" "buy" "again" 0.8 [] t2)
                                    (meta-of "t-1")))
        "an entry id already in the graph is not transacted twice")
    (is (pos? (db/retract-entry! conn "f-2")))
    (is (= [{"service" "filings" "findings" "1" "newest" (str t0) "oldest" (str t0)}
            {"service" "x-search" "findings" "1" "newest" (str t1) "oldest" (str t1)}]
           (q/coverage @conn {"ticker" "ACME"})))
    (is (pos? (db/retract-entry! conn "e-1")))
    (is (= [] (q/facts @conn {"kind" "person" "name" "Dana Vale"})))
    (is (= ["ceo" "ticker"] (mapv #(get % "predicate") (q/neighbors @conn {"kind" "company" "name" "ACME Robotics"})))
        "the entity node stays for the relations that still cite it")
    (testing "the derived ticker edge goes with its last supporting finding"
      (is (pos? (db/retract-entry! conn "f-1")))
      (is (= ["ceo"] (mapv #(get % "predicate") (q/neighbors @conn {"kind" "company" "name" "ACME Robotics"})))))))

(deftest datalog-is-off-by-default
  (let [db @(seeded-conn)]
    (is (:error (q/run db {"q" "datalog" "query" "[:find ?k :where [_ :entity/key ?k]]"})))
    (System/setProperty "superfriends.graph.raw" "true")
    (try
      (let [{:keys [rows error]} (q/run db {"q" "datalog" "query" "[:find ?k :where [_ :entity/key ?k]]"})]
        (is (nil? error))
        (is (= #{"\"ticker:ACME\"" "\"company:ACME Robotics\"" "\"person:Dana Vale\"" "\"company:Zeta Corp\""}
               (set (map #(get % "k") rows)))))
      (finally (System/clearProperty "superfriends.graph.raw")))
    (is (:error (q/run db {"q" "nope"})))
    (is (:error (q/run db {})))))
