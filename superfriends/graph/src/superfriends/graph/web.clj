(ns superfriends.graph.web
  "The analyst UI's server: http-kit on SUPERFRIENDS_GRAPH_HTTP_PORT (default 7893;
  0 or a negative number switches it off; the system property
  superfriends.graph.http-port is honoured too). It serves resources/public, the
  whole DataScript db as transit, every transaction as a Server-Sent Event, a
  health line, and two plain space writes (an Inquiry, an Approval). The peer
  stays an asset peer: no agent card, no console, and no auth on these routes,
  so the server binds 127.0.0.1 unless SUPERFRIENDS_GRAPH_HTTP_BIND says otherwise."
  (:require [agentspaces.fleet :as fleet]
            [agentspaces.space :as space]
            [clojure.data.json :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [cognitect.transit :as transit]
            [datascript.core :as d]
            [datascript.transit :as dt]
            [org.httpkit.server :as http]
            [superfriends.graph.db :as db])
  (:import (ai.badmonkey.agentspaces.api.space EntryHandle)
           (ai.badmonkey.agentspaces.peering.node GroupRuntime)
           (ai.badmonkey.agentspaces.superfriends.wire Approval Hall Inquiry)
           (java.io ByteArrayInputStream ByteArrayOutputStream)
           (java.time Instant)
           (java.util.concurrent Executors ScheduledExecutorService TimeUnit)))

(set! *warn-on-reflection* true)

(def default-port 7893)
(def default-bind "127.0.0.1")
(def opened-by "graph-ui")
(def inquiry-lease "1h")
(def approval-lease "1h")
(def default-max-age-minutes 360)
(def heartbeat-seconds 15)

(defn configured-port
  "SUPERFRIENDS_GRAPH_HTTP_PORT, else the system property superfriends.graph.http-port,
  else 7893. Unparseable values fall back to the default."
  []
  (let [v (or (not-empty (System/getenv "SUPERFRIENDS_GRAPH_HTTP_PORT"))
              (not-empty (System/getProperty "superfriends.graph.http-port")))]
    (if v
      (try (Long/parseLong (str/trim v)) (catch NumberFormatException _ default-port))
      default-port)))

(defn configured-bind []
  (or (not-empty (System/getenv "SUPERFRIENDS_GRAPH_HTTP_BIND"))
      (not-empty (System/getProperty "superfriends.graph.http-bind"))
      default-bind))

;; ---------------------------------------------------------------- transit

(def write-handlers
  "datascript-transit's handlers plus java.time.Instant as transit's \"m\" (millis),
  which the browser reads as a js/Date."
  (assoc dt/write-handlers
         Instant (transit/write-handler "m" (fn [^Instant i] (str (.toEpochMilli i))))))

(defn write-transit-str
  "A value (the db, a tx report) as a transit+json string."
  ^String [o]
  (let [os (ByteArrayOutputStream.)]
    (transit/write (transit/writer os :json {:handlers write-handlers}) o)
    (.toString os "UTF-8")))

(defn read-transit-str
  "The server-side reader (tests): datascript's handlers; \"m\" comes back as a java.util.Date."
  [^String s]
  (transit/read (transit/reader (ByteArrayInputStream. (.getBytes s "UTF-8")) :json
                                {:handlers dt/read-handlers})))

(defn tx-ops
  "A transaction report's datoms as the :db/add / :db/retract ops the browser
  mirror transacts; entity ids are the server's, so the mirror stays aligned."
  [tx-data]
  (mapv (fn [datom] [(if (:added datom) :db/add :db/retract) (:e datom) (:a datom) (:v datom)]) tx-data))

;; ------------------------------------------------------------------- SSE

(defn sse-event
  "One Server-Sent Event frame."
  [event-name data]
  (str "event: " event-name "\n"
       (str/join (map #(str "data: " % "\n") (str/split-lines data)))
       "\n"))

(defn- broadcast! [clients frame]
  (doseq [ch @clients]
    (http/send! ch frame false)))

(defn- stream
  "GET /api/stream: a channel that gets a `tx` event per DataScript transaction
  and a comment every 15 s. Nothing on connect; the client fetches /api/db first."
  [{:keys [clients]} req]
  (http/as-channel req
                   {:on-open (fn [ch]
                               (http/send! ch {:status 200
                                               :headers {"Content-Type" "text/event-stream; charset=utf-8"
                                                         "Cache-Control" "no-cache"
                                                         "X-Accel-Buffering" "no"}
                                               :body ": connected\n\n"}
                                           false)
                               (swap! clients conj ch))
                    :on-close (fn [ch _] (swap! clients disj ch))}))

;; ---------------------------------------------------------------- routes

(def content-types
  {"html" "text/html; charset=utf-8" "js" "application/javascript; charset=utf-8"
   "css" "text/css; charset=utf-8" "map" "application/json" "svg" "image/svg+xml"
   "png" "image/png" "ico" "image/x-icon" "woff2" "font/woff2"})

(defn- json-response [status m]
  {:status status
   :headers {"Content-Type" "application/json; charset=utf-8" "Cache-Control" "no-cache"}
   :body (json/write-str m)})

(defn- read-json [{:keys [body]}]
  (if body (json/read (io/reader body) :key-fn keyword) {}))

(defn- static
  "GET /, /index.html, /js/* and /css/* from resources/public."
  [uri]
  (let [path (if (contains? #{"/" "/index.html"} uri) "/index.html" uri)]
    (when (and (not (str/includes? path ".."))
               (re-matches #"/(index\.html|js/[^/]+|css/[^/]+)" path))
      (when-let [res (io/resource (str "public" path))]
        {:status 200
         :headers {"Content-Type" (get content-types (last (str/split path #"\.")) "application/octet-stream")
                   "Cache-Control" "no-cache"}
         :body (io/input-stream res)}))))

(defn stamp
  "INQ- plus a short base-36 time stamp, as the planner's console makes them."
  []
  (str "INQ-" (str/upper-case (Long/toString (System/currentTimeMillis) 36))))

(defn- bad-request [message]
  (throw (ex-info message {:status 400})))

(defn- entry-id [^EntryHandle handle]
  (str (.value (.entryId handle))))

(defn open-inquiry!
  "Writes an Inquiry into the fleet's inquiries space; the watch brings it into the db."
  [system {:keys [ticker question maxAgeMinutes]}]
  (let [ticker (str/upper-case (str/trim (str ticker)))
        max-age (cond (nil? maxAgeMinutes) default-max-age-minutes
                      (number? maxAgeMinutes) (int maxAgeMinutes)
                      :else (Integer/parseInt (str/trim (str maxAgeMinutes))))]
    (when (str/blank? ticker) (bad-request "an inquiry needs a ticker"))
    (let [id (stamp)
          inquiry (Inquiry. id ticker (str/trim (str question)) max-age "" opened-by (Instant/now))
          handle (space/write! (fleet/space system Hall/INQUIRIES) inquiry
                               {:lease inquiry-lease
                                :tags {Hall/TAG_INQUIRY id Hall/TAG_TICKER ticker Hall/TAG_SERVICE opened-by}})]
      {:inquiryId id :ticker ticker :entryId (entry-id handle)})))

(defn approve!
  "Writes an Approval(inquiryId, position:<id>, graph-ui) into orders; the ticker tag
  comes from what the graph already knows about the inquiry."
  [system conn {:keys [inquiryId]}]
  (let [id (str/trim (str inquiryId))]
    (when (str/blank? id) (bad-request "name the inquiry to approve"))
    (let [ticker (db/ticker-for-inquiry @conn id)
          approval (Approval. id (Hall/positionProposal id) opened-by (Instant/now))
          handle (space/write! (fleet/space system Hall/ORDERS) approval
                               {:lease approval-lease
                                :tags (cond-> {Hall/TAG_INQUIRY id Hall/TAG_SERVICE opened-by}
                                        ticker (assoc Hall/TAG_TICKER ticker))})]
      {:inquiryId id :decisionId (.decisionId approval) :entryId (entry-id handle)})))

(defn health [system conn]
  {:peer (try (.value (fleet/peer-id system)) (catch Exception _ ""))
   :members (try (count (.allMembers (.membership ^GroupRuntime (:runtime system)))) (catch Exception _ 0))
   :datoms (count @conn)})

(defn handler
  "The ring handler over the state map {:system :conn :clients}."
  [{:keys [system conn] :as state}]
  (fn [{:keys [request-method uri] :as req}]
    (try
      (or (case [request-method uri]
            [:get "/api/db"] {:status 200
                              :headers {"Content-Type" "application/transit+json; charset=utf-8"
                                        "Cache-Control" "no-cache"}
                              :body (write-transit-str @conn)}
            [:get "/api/stream"] (stream state req)
            [:get "/api/health"] (json-response 200 (health system conn))
            [:post "/api/inquiries"] (json-response 200 (open-inquiry! system (read-json req)))
            [:post "/api/approvals"] (json-response 200 (approve! system conn (read-json req)))
            nil)
          (when (= :get request-method) (static uri))
          (json-response 404 {:error (str "no route " (name request-method) " " uri)}))
      (catch clojure.lang.ExceptionInfo e
        (json-response (or (:status (ex-data e)) 500) {:error (ex-message e)}))
      (catch Exception e
        (json-response 500 {:error (str e)})))))

;; ------------------------------------------------------------ start/stop

(defn start!
  "Starts the server for a started system and its conn. `opts`: :port (default
  `configured-port`; 0 or negative returns nil, no server), :ip (default
  `configured-bind`). Returns {:server :port :clients :heartbeat :conn}."
  [{:keys [system conn] :as opts}]
  (let [port (long (or (:port opts) (configured-port)))]
    (when (pos? port)
      (let [clients (atom #{})
            state {:system system :conn conn :clients clients}
            server (http/run-server (handler state) {:port port
                                                     :ip (or (:ip opts) (configured-bind))
                                                     :legacy-return-value? false})
            heartbeat (doto (Executors/newSingleThreadScheduledExecutor)
                        (.scheduleAtFixedRate (fn [] (broadcast! clients ": ping\n\n"))
                                              heartbeat-seconds heartbeat-seconds TimeUnit/SECONDS))]
        (d/listen! conn ::stream
                   (fn [{:keys [tx-data]}]
                     (when (and (seq tx-data) (seq @clients))
                       (broadcast! clients (sse-event "tx" (write-transit-str {:tx-data (tx-ops tx-data)}))))))
        {:server server :port (http/server-port server) :clients clients :heartbeat heartbeat :conn conn}))))

(defn stop! [{:keys [server heartbeat clients conn]}]
  (when conn (d/unlisten! conn ::stream))
  (when heartbeat (.shutdownNow ^ScheduledExecutorService heartbeat))
  (when clients (doseq [ch @clients] (try (http/close ch) (catch Exception _))))
  (when server (http/server-stop! server)))
