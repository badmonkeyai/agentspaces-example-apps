(ns superfriends.graph.queries
  "The seven named queries of the graph asset (CONTRACT.md §6). Each takes the
  DataScript db value and the string parameter map the caller sent, and returns
  rows: vectors of maps from String to String (EDN for anything structured).
  `datalog` is refused unless SUPERFRIENDS_GRAPH_RAW=true."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [datascript.core :as d]
            [superfriends.graph.db :as db])
  (:import (java.time Instant)))

(set! *warn-on-reflection* true)

;; ----------------------------------------------------------------- rows

(defn row
  "A result row: every key a string, every value its string form (nil -> \"\")."
  [m]
  (into {} (map (fn [[k v]] [(name k) (if (nil? v) "" (str v))])) m))

(defn- iso [^Instant t] (if t (str t) ""))

(defn- param [params k default]
  (let [v (get params k)]
    (if (or (nil? v) (str/blank? v)) default v)))

(defn- int-param [params k default]
  (try (Integer/parseInt (str/trim (param params k (str default))))
       (catch Exception _ default)))

(defn- entity-id [db kind name]
  (d/entid db [:entity/key (db/entity-key kind name)]))

(defn- key-of [db eid]
  (:entity/key (d/entity db eid)))

;; ----------------------------------------------------------------- facts

(defn facts
  "Every attribute of one entity with its source and asOf."
  [db {:strs [kind name]}]
  (if-let [e (and kind name (entity-id db kind name))]
    (->> (:entity/fact (d/entity db e))
         (map (fn [f] {:attribute (:fact/attribute f) :value (:fact/value f)
                       :source (:fact/source f) :asOf (iso (:fact/as-of f))}))
         (sort-by (juxt :attribute :asOf :value))
         (mapv row))
    []))

;; ------------------------------------------------------------- relations

(defn- relation-row [db r]
  (let [rel (d/entity db r)]
    {:subject (key-of db (:db/id (:relation/subject rel)))
     :predicate (:relation/predicate rel)
     :object (key-of db (:db/id (:relation/object rel)))
     :confidence (:relation/confidence rel)
     :source (:relation/source rel)
     :asOf (iso (:relation/as-of rel))}))

(defn- relations-touching
  "Relation entity ids whose subject or object is in `eids`."
  [db eids]
  (into #{}
        (mapcat (fn [e]
                  (concat (d/q '[:find [?r ...] :in $ ?e :where [?r :relation/subject ?e]] db e)
                          (d/q '[:find [?r ...] :in $ ?e :where [?r :relation/object ?e]] db e))))
        eids))

(defn- other-end [db r e]
  (let [rel (d/entity db r)
        s (:db/id (:relation/subject rel))
        o (:db/id (:relation/object rel))]
    (if (= s e) o s)))

(defn neighbors
  "The subgraph around an entity to `depth` (default 1), optionally only one predicate."
  [db {:strs [kind name predicate] :as params}]
  (let [depth (max 1 (int-param params "depth" 1))]
    (if-let [start (and kind name (entity-id db kind name))]
      (loop [frontier #{start} visited #{start} seen-relations #{} d 0]
        (if (or (>= d depth) (empty? frontier))
          (->> seen-relations
               (map #(relation-row db %))
               (filter #(or (nil? predicate) (str/blank? predicate) (= predicate (:predicate %))))
               (sort-by (juxt :subject :predicate :object :asOf))
               (mapv #(row (select-keys % [:subject :predicate :object :confidence :source]))))
          (let [rels (relations-touching db frontier)
                next-nodes (into #{} (comp (mapcat (fn [r] (map #(other-end db r %) frontier)))
                                           (remove visited))
                                 rels)]
            (recur next-nodes (into visited next-nodes) (into seen-relations rels) (inc d)))))
      [])))

(defn path
  "The shortest chain of relations between two entities (BFS, undirected, up to
  maxDepth, default 4): rows of step, subject, predicate, object."
  [db {:strs [from to] :as params}]
  (let [max-depth (max 1 (int-param params "maxDepth" 4))
        [fk fn'] (db/parse-key from)
        [tk tn] (db/parse-key to)
        start (and fk (entity-id db fk fn'))
        goal (and tk (entity-id db tk tn))]
    (if (and start goal)
      (if (= start goal)
        []
        (loop [frontier [start] parents {start nil} d 0]
          (cond
            (contains? parents goal)
            (->> (loop [e goal chain ()]
                   (if-let [[prev r] (get parents e)]
                     (recur prev (cons r chain))
                     chain))
                 (map-indexed (fn [i r]
                                (let [{:keys [subject predicate object]} (relation-row db r)]
                                  (row {:step (inc i) :subject subject :predicate predicate :object object}))))
                 vec)

            (or (>= d max-depth) (empty? frontier)) []

            :else
            (let [[next-frontier parents']
                  (reduce (fn [[nf ps] e]
                            (reduce (fn [[nf ps] r]
                                      (let [o (other-end db r e)]
                                        (if (contains? ps o)
                                          [nf ps]
                                          [(conj nf o) (assoc ps o [e r])])))
                                    [nf ps]
                                    (sort (relations-touching db [e]))))
                          [[] parents]
                          frontier)]
              (recur next-frontier parents' (inc d))))))
      [])))

;; -------------------------------------------------------------- timeline

(defn- timeline-row [db e]
  (let [x (d/entity db e)
        as-of (:prov/as-of x)
        base {:asOf (iso as-of) :source "" :service "" :entryId (:prov/entry-id x)}]
    (merge base
           (case (:record/type x)
             "finding" {:kind (:finding/kind x) :text (:finding/text x)
                        :source (:finding/source x) :service (:finding/service x)}
             "sentiment-score" {:kind "sentiment"
                                :text (str "score " (:sentiment/score x) " over " (:sentiment/sample x) " posts")
                                :source (:sentiment/service x) :service (:sentiment/service x)}
             "sentiment-estimate" {:kind "sentiment-estimate"
                                   :text (str "settled value " (:estimate/value x) " after " (:estimate/ticks x) " ticks")
                                   :source "chair"}
             "thesis" {:kind "thesis" :text (str (:thesis/position x) ": " (:thesis/rationale x))
                       :source (:thesis/author x) :service (:thesis/author x)}
             "ballot" {:kind "ballot" :text (str (:ballot/option x) " on " (:ballot/proposal x))
                       :source (:ballot/voter x)}
             "decision" {:kind "decision" :text (str (:decision/winner x) " " (:decision/tally x))
                         :source (:decision/proposal x)}
             "fill" {:kind "fill" :text (str (:fill/side x) " " (:fill/quantity x) " @ " (:fill/price x))
                     :source (:fill/filled-by x) :service (:fill/filled-by x)}
             {:kind (:record/type x) :text ""}))))

(defn- records-about-ticker [db ticker types]
  (if-let [t (entity-id db "ticker" ticker)]
    (d/q '[:find [?x ...] :in $ ?t [?type ...] :where
           [?x :about/ticker ?t] [?x :record/type ?type]] db t types)
    []))

(defn timeline
  "Findings, sentiment, theses, ballots, decisions and fills for a ticker, oldest first."
  [db {:strs [ticker since]}]
  (if (str/blank? ticker)
    []
    (let [since-t (when-not (str/blank? since) (try (Instant/parse since) (catch Exception _ nil)))]
      (->> (records-about-ticker db ticker db/timeline-types)
           (map #(timeline-row db %))
           (filter #(or (nil? since-t) (not (.isBefore (Instant/parse ^String (:asOf %)) since-t))))
           (sort-by (juxt :asOf :kind :text))
           (mapv #(row (select-keys % [:asOf :kind :text :source :service])))))))

;; -------------------------------------------------------------- coverage

(defn coverage
  "Per service: how many findings, the newest and the oldest asOf, for a ticker
  (or an inquiryId). A service that reported done with nothing counts as 0."
  [db {:strs [ticker inquiryId]}]
  (let [findings (cond
                   (not (str/blank? ticker))
                   (d/q '[:find ?f ?s ?t :in $ ?ticker :where
                          [?f :finding/ticker ?ticker] [?f :finding/service ?s] [?f :finding/as-of ?t]]
                        db ticker)
                   (not (str/blank? inquiryId))
                   (d/q '[:find ?f ?s ?t :in $ ?i :where
                          [?f :finding/inquiry ?i] [?f :finding/service ?s] [?f :finding/as-of ?t]]
                        db inquiryId)
                   :else #{})
        dones (cond
                (not (str/blank? ticker))
                (d/q '[:find ?s ?t :in $ ?ticker :where
                       [(str "ticker:" ?ticker) ?k] [?tk :entity/key ?k]
                       [?x :about/ticker ?tk] [?x :record/type "service-done"]
                       [?x :done/service ?s] [?x :prov/as-of ?t]] db ticker)
                (not (str/blank? inquiryId))
                (d/q '[:find ?s ?t :in $ ?i :where
                       [?x :record/inquiry ?i] [?x :record/type "service-done"]
                       [?x :done/service ?s] [?x :prov/as-of ?t]] db inquiryId)
                :else #{})
        ;; One tuple per finding entity: findings written in one batch share an asOf, and a
        ;; [service asOf] set would collapse them into one.
        by-service (group-by second findings)
        done-services (into #{} (map first) dones)]
    (->> (into (set (keys by-service)) done-services)
         sort
         (mapv (fn [service]
                 (let [times (sort (map #(nth % 2) (get by-service service)))]
                   (row {:service service
                         :findings (count times)
                         :newest (iso (last times))
                         :oldest (iso (first times))})))))))

;; -------------------------------------------------------- contradictions

(def ^:private positive-words
  #{"up" "gain" "gains" "beat" "beats" "growth" "bullish" "strong" "surge" "rally" "record" "upgrade"
    "outperform" "positive" "buy" "profit" "rise" "rises" "rose" "high" "higher"})

(def ^:private negative-words
  #{"down" "loss" "losses" "miss" "misses" "decline" "bearish" "weak" "plunge" "selloff" "downgrade"
    "underperform" "negative" "sell" "deficit" "fall" "falls" "fell" "low" "lower"})

(defn- polarity [text]
  (let [words (set (map str/lower-case (re-seq #"[A-Za-z]+" (str text))))
        pos (count (filter positive-words words))
        neg (count (filter negative-words words))]
    (cond (> pos neg) :positive (> neg pos) :negative :else :neutral)))

(defn- pairs [xs]
  (let [v (vec xs)]
    (for [i (range (count v)) j (range (inc i) (count v))] [(v i) (v j)])))

(defn contradictions
  "Opposing claims about one ticker, each pair with both sources: theses of one
  inquiry with different positions, and findings of one kind whose texts carry
  opposite sentiment words."
  [db {:strs [ticker]}]
  (if (str/blank? ticker)
    []
    (let [records (map #(d/entity db %) (records-about-ticker db ticker #{"thesis" "finding"}))
          theses (filter #(= "thesis" (:record/type %)) records)
          findings (filter #(= "finding" (:record/type %)) records)
          thesis-rows (for [[_ group] (sort-by key (group-by :record/inquiry theses))
                            [a b] (pairs (sort-by (juxt :thesis/author :prov/entry-id) group))
                            :when (not= (:thesis/position a) (:thesis/position b))]
                        {:subject (str "ticker:" ticker " position (inquiry " (:record/inquiry a) ")")
                         :a (str (:thesis/author a) ": " (:thesis/position a))
                         :b (str (:thesis/author b) ": " (:thesis/position b))
                         :sourceA (:prov/entry-id a)
                         :sourceB (:prov/entry-id b)})
          finding-rows (for [[kind group] (sort-by key (group-by :finding/kind findings))
                             [a b] (pairs (sort-by (juxt :prov/as-of :prov/entry-id) group))
                             :let [pa (polarity (:finding/text a)) pb (polarity (:finding/text b))]
                             :when (and (not= pa pb) (not= :neutral pa) (not= :neutral pb))]
                         {:subject (str "ticker:" ticker " " kind)
                          :a (:finding/text a)
                          :b (:finding/text b)
                          :sourceA (:finding/source a)
                          :sourceB (:finding/source b)})]
      (mapv row (concat thesis-rows finding-rows)))))

;; --------------------------------------------------------------- datalog

(defn raw-allowed?
  "Whether the raw `datalog` query is switched on (SUPERFRIENDS_GRAPH_RAW=true)."
  []
  (= "true" (str/lower-case (str (or (System/getenv "SUPERFRIENDS_GRAPH_RAW")
                                     (System/getProperty "superfriends.graph.raw")
                                     "false")))))

(defn- find-columns
  "The :find variables of a vector-form query, as column names without the '?'."
  [query]
  (let [q (if (map? query) (:find query) (->> query (drop-while #(not= :find %)) rest (take-while symbol?)))]
    (mapv #(str/replace (str %) #"^\?" "") q)))

(defn datalog
  "A raw Datalog query over the graph: `query` (EDN) and `args` (an EDN vector of
  inputs after the db). Returns {:rows ..} or {:error ..}."
  [db {:strs [query args]}]
  (cond
    (not (raw-allowed?))
    {:error "raw datalog queries are off; set SUPERFRIENDS_GRAPH_RAW=true to enable them"}

    (str/blank? query)
    {:error "the 'query' parameter is required"}

    :else
    (try
      (let [q (edn/read-string query)
            inputs (if (str/blank? args) [] (edn/read-string args))
            columns (find-columns q)
            result (apply d/q q db inputs)
            tuples (cond (set? result) (sort-by pr-str result)
                         (sequential? result) result
                         :else [[result]])]
        {:rows (mapv (fn [tuple]
                       (let [tuple (if (sequential? tuple) tuple [tuple])]
                         (row (zipmap (if (= (count columns) (count tuple)) columns
                                          (map #(str "c" %) (range (count tuple))))
                                      (map pr-str tuple)))))
                     tuples)})
      (catch Exception e {:error (str "datalog query failed: " (.getMessage e))}))))

;; ---------------------------------------------------------------- dispatch

(def names
  "The named queries, in the order the AssetCard lists them."
  ["facts" "neighbors" "path" "timeline" "coverage" "contradictions" "datalog"])

(defn run
  "Dispatches on the `q` parameter: {:rows [...]} or {:error \"...\"}."
  [db params]
  (let [params (into {} (map (fn [[k v]] [(str k) (some-> v str)])) params)]
    (case (get params "q")
      "facts" {:rows (facts db params)}
      "neighbors" {:rows (neighbors db params)}
      "path" {:rows (path db params)}
      "timeline" {:rows (timeline db params)}
      "coverage" {:rows (coverage db params)}
      "contradictions" {:rows (contradictions db params)}
      "datalog" (datalog db params)
      nil {:error (str "the 'q' parameter is required; one of " (str/join ", " names))}
      {:error (str "unknown query '" (get params "q") "'; one of " (str/join ", " names))})))
