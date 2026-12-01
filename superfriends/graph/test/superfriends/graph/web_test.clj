(ns superfriends.graph.web-test
  "The analyst UI's server over a real observer fleet: an observer founds the
  group on a free port, the graph peer joins it with the web server on another
  free port, and plain HTTP asserts the routes. The two POSTs are read back from
  the observer's own spaces, so they are real fleet writes."
  (:require [clojure.data.json :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [agentspaces.fleet :as afleet]
            [agentspaces.space :as space]
            [datascript.core :as d]
            [superfriends.graph.core :as core]
            [superfriends.graph.db :as db]
            [superfriends.graph.fleet :as fleet]
            [superfriends.graph.web :as web])
  (:import (ai.badmonkey.agentspaces.superfriends.wire Approval Entity Finding Hall Inquiry Ref Relation Source Thesis)
           (java.io BufferedReader InputStreamReader)
           (java.net ServerSocket Socket URI)
           (java.net.http HttpClient HttpRequest HttpRequest$BodyPublishers HttpResponse$BodyHandlers)
           (java.time Duration Instant)))

(defn- free-port []
  (with-open [socket (ServerSocket. 0)]
    (.getLocalPort socket)))

(defn- await-truthy [timeout-ms f]
  (let [deadline (+ (System/nanoTime) (* timeout-ms 1000000))]
    (loop []
      (or (f)
          (when (< (System/nanoTime) deadline)
            (Thread/sleep 100)
            (recur))))))

(def ^:private client (HttpClient/newHttpClient))

(defn- http-get [url]
  (let [r (.send client (.build (.GET (HttpRequest/newBuilder (URI/create url)))) (HttpResponse$BodyHandlers/ofString))]
    {:status (.statusCode r) :body (.body r)
     :content-type (.orElse (.firstValue (.headers r) "content-type") "")}))

(defn- http-post [url m]
  (let [r (.send client (-> (HttpRequest/newBuilder (URI/create url))
                            (.header "Content-Type" "application/json")
                            (.POST (HttpRequest$BodyPublishers/ofString (json/write-str m)))
                            .build)
                 (HttpResponse$BodyHandlers/ofString))]
    {:status (.statusCode r) :body (.body r)}))

(def t0 (Instant/parse "2026-10-01T10:00:00Z"))

(defn- seed!
  "A few records straight into the peer's conn, as db_test does."
  [conn]
  (let [meta-of (fn [id] {:entry-id id :issuer "peer/agent" :tags {"inquiry" "INQ-1" "ticker" "ACME"} :seen t0})]
    (db/transact-entry! conn (Finding. "INQ-1" "filings" "ACME" "filing" "ACME Robotics reports record revenue growth"
                                       [(Ref/ticker "ACME") (Ref/company "ACME Robotics")]
                                       [(Source/url "https://sec.example/acme-10k" "10-K")] 0.9 t0)
                        (meta-of "f-1"))
    (db/transact-entry! conn (Entity. "INQ-1" "person" "Dana Vale" {"title" "CEO"}
                                      [(Source/url "https://sec.example/def14a" "proxy")] t0)
                        (meta-of "e-1"))
    (db/transact-entry! conn (Relation. "INQ-1" "entity-lookup" (Ref/company "ACME Robotics") "ceo" (Ref/person "Dana Vale")
                                        [(Source/url "https://sec.example/def14a" "proxy")] 0.95 t0)
                        (meta-of "r-1"))
    (db/transact-entry! conn (Thesis. "INQ-1" "ACME" "analyst-gpt" "buy" "revenue growth" 0.8 [] t0)
                        (meta-of "t-1"))))

(deftest transit-round-trip-keeps-every-datom
  (let [conn (db/create-conn)]
    (seed! conn)
    (let [back (web/read-transit-str (web/write-transit-str @conn))]
      (is (= (count @conn) (count back)))
      (is (= (set (map (juxt :e :a) (d/datoms @conn :eavt)))
             (set (map (juxt :e :a) (d/datoms back :eavt)))))
      (is (instance? java.util.Date (d/q '[:find ?t . :where [?f :record/type "finding"] [?f :prov/as-of ?t]] back))
          "an Instant travels as transit's \"m\" (a js/Date in the browser)"))
    (is (= [[:db/add 1 :a "x"] [:db/retract 2 :b 3]]
           (web/tx-ops [(d/datom 1 :a "x" 536870913 true) (d/datom 2 :b 3 536870913 false)])))
    (is (= "event: tx\ndata: a\ndata: b\n\n" (web/sse-event "tx" "a\nb")))))

(deftest the-routes-over-an-observer-fleet
  (let [observer-port (free-port)
        graph-port (free-port)
        http-port (free-port)
        observer (afleet/start (-> (fleet/config {:bind (str "127.0.0.1:" observer-port) :seeds []})
                                   (assoc-in [:group :agent] "observer")))
        peer (core/start {:bind (str "127.0.0.1:" graph-port)
                          :seeds [(str "127.0.0.1:" observer-port)]
                          :freshness (Duration/ofSeconds 1)
                          :http-port http-port})
        base (str "http://127.0.0.1:" http-port)
        conn (:conn peer)]
    (try
      (is (= http-port (:port (:web peer))))
      (seed! conn)

      (testing "the page and the static files"
        (let [{:keys [status body content-type]} (http-get (str base "/"))]
          (is (= 200 status))
          (is (str/starts-with? content-type "text/html"))
          (is (str/includes? body "id=\"app\"")))
        (is (= 200 (:status (http-get (str base "/index.html")))))
        (is (= 200 (:status (http-get (str base "/css/app.css")))))
        (is (= 404 (:status (http-get (str base "/nope")))))
        (is (= 404 (:status (http-get (str base "/js/../schema.edn"))))))

      (testing "GET /api/health is JSON"
        (let [{:keys [status body content-type]} (http-get (str base "/api/health"))
              m (json/read-str body)]
          (is (= 200 status))
          (is (str/starts-with? content-type "application/json"))
          (is (not (str/blank? (get m "peer"))))
          (is (number? (get m "members")))
          (is (= (count @conn) (get m "datoms")))))

      (testing "GET /api/db is the whole db as transit"
        (let [{:keys [status body content-type]} (http-get (str base "/api/db"))
              back (web/read-transit-str body)]
          (is (= 200 status))
          (is (str/starts-with? content-type "application/transit+json"))
          (is (= (count @conn) (count back)))
          (is (= "person:Dana Vale" (:entity/key (d/entity back [:entity/key "person:Dana Vale"]))))))

      (testing "GET /api/stream delivers a tx event after a transact"
        (with-open [socket (doto (Socket. "127.0.0.1" (int http-port)) (.setSoTimeout 10000))]
          (let [out (.getOutputStream socket)
                in (BufferedReader. (InputStreamReader. (.getInputStream socket) "UTF-8"))]
            (.write out (.getBytes (str "GET /api/stream HTTP/1.1\r\nHost: 127.0.0.1\r\nAccept: text/event-stream\r\n\r\n") "UTF-8"))
            (.flush out)
            (is (str/starts-with? (.readLine in) "HTTP/1.1 200"))
            ;; headers, then the ": connected" comment
            (loop [] (when-not (str/blank? (.readLine in)) (recur)))
            (is (await-truthy 5000 #(seq @(:clients (:web peer)))))
            (db/transact-entry! conn (Thesis. "INQ-1" "ACME" "analyst-grok" "sell" "weak posts" 0.6 [] t0)
                                {:entry-id "t-2" :issuer "peer/agent" :tags {} :seen t0})
            (let [lines (loop [acc []]
                          (let [line (.readLine in)]
                            (if (or (nil? line) (and (str/starts-with? line "data:") (seq acc)))
                              (conj acc line)
                              (recur (conj acc line)))))
                  event-line (some #(when (str/starts-with? % "event:") %) lines)
                  data-line (some #(when (str/starts-with? % "data:") %) lines)
                  {:keys [tx-data]} (web/read-transit-str (str/trim (subs data-line 5)))]
              (is (= "event: tx" event-line))
              (is (some #(and (= :db/add (first %)) (= :thesis/author (nth % 2)) (= "analyst-grok" (nth % 3))) tx-data)
                  (pr-str tx-data))))))

      (testing "POST /api/inquiries writes an Inquiry the observer reads back"
        (let [{:keys [status body]} (http-post (str base "/api/inquiries")
                                               {:ticker "acme" :question "Is ACME a buy?" :maxAgeMinutes 120})
              m (json/read-str body)
              id (get m "inquiryId")]
          (is (= 200 status) body)
          (is (str/starts-with? (str id) "INQ-"))
          (is (= "ACME" (get m "ticker")))
          (let [seen (space/read (afleet/space observer Hall/INQUIRIES) Inquiry {:where {:inquiryId id} :timeout "15s"})]
            (is (= "Is ACME a buy?" (:question seen)))
            (is (= web/opened-by (:openedBy seen)))
            (is (= 120 (:maxAgeMinutes seen))))
          (is (await-truthy 5000 #(d/q '[:find ?e . :in $ ?id :where [?e :inquiry/id ?id]] @conn id))
              "the watch brought the inquiry into the db")
          (is (= 400 (:status (http-post (str base "/api/inquiries") {:ticker "" :question "?"}))))

          (testing "POST /api/approvals writes an Approval into orders"
            (let [{:keys [status body]} (http-post (str base "/api/approvals") {:inquiryId id})
                  m (json/read-str body)]
              (is (= 200 status) body)
              (is (= (str "position:" id) (get m "decisionId")))
              (let [seen (space/read (afleet/space observer Hall/ORDERS) Approval {:where {:inquiryId id} :timeout "15s"})]
                (is (= web/opened-by (:approvedBy seen)))
                (is (= (str "position:" id) (:decisionId seen))))
              (is (await-truthy 5000 #(d/q '[:find ?e . :in $ ?id :where [?e :approval/inquiry ?id]] @conn id)))
              (is (= 400 (:status (http-post (str base "/api/approvals") {}))))))))
      (finally
        (core/stop! peer)
        (afleet/stop! observer)))))
