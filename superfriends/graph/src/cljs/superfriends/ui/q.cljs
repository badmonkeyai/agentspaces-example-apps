(ns superfriends.ui.q
  "Pure reads over the mirrored db for the views. Records carry :record/type,
  :record/inquiry, :about/ticker and :prov/*; entities :entity/key, kind, name."
  (:require [cljs.reader :as reader]
            [clojure.string :as str]
            [datascript.core :as d]))

(defn edn [s]
  (try (reader/read-string (str s)) (catch :default _ nil)))

(defn iso [d]
  (if (instance? js/Date d)
    (-> (.toISOString d) (subs 0 19) (str/replace "T" " "))
    (str d)))

(defn millis [d] (if (instance? js/Date d) (.getTime d) 0))

(defn records
  "Every record entity of `type`, newest first."
  [db type]
  (->> (d/q '[:find [?e ...] :in $ ?t :where [?e :record/type ?t]] db type)
       (map #(d/entity db %))
       (sort-by (comp - millis :prov/as-of))))

(defn by-inquiry [db type inquiry-id]
  (->> (d/q '[:find [?e ...] :in $ ?t ?i :where [?e :record/type ?t] [?e :record/inquiry ?i]] db type inquiry-id)
       (map #(d/entity db %))
       (sort-by (comp millis :prov/as-of))))

(defn tickers [db]
  (sort (d/q '[:find [?n ...] :where [?e :entity/kind "ticker"] [?e :entity/name ?n]] db)))

(defn ticker-eid [db ticker]
  (d/entid db [:entity/key (str "ticker:" ticker)]))

(defn records-about [db ticker]
  (when-let [t (ticker-eid db ticker)]
    (->> (d/q '[:find [?e ...] :in $ ?t :where [?e :about/ticker ?t]] db t)
         (map #(d/entity db %)))))

;; --------------------------------------------------------------- inquiries

(defn inquiry-summary
  "Everything the Ask card shows for one inquiry entity."
  [db inq]
  (let [id (:inquiry/id inq)
        expected (first (by-inquiry db "evidence-expected" id))
        dones (by-inquiry db "service-done" id)
        done-names (into #{} (map :done/service) dones)
        decision (last (by-inquiry db "decision" id))
        approval (last (by-inquiry db "approval" id))]
    {:id id
     :inquiry inq
     :expected (or (edn (:expected/service-names expected)) [])
     :done done-names
     :findings (count (d/q '[:find [?f ...] :in $ ?i :where [?f :finding/inquiry ?i]] db id))
     :theses (by-inquiry db "thesis" id)
     :estimate (last (by-inquiry db "sentiment-estimate" id))
     :ballots (by-inquiry db "ballot" id)
     :decision decision
     :tally (when decision (edn (:decision/tally decision)))
     :approval approval
     :fills (by-inquiry db "fill" id)
     :position (last (by-inquiry db "position" id))
     :dossier (last (by-inquiry db "dossier" id))
     :closed (last (by-inquiry db "inquiry-closed" id))}))

;; ---------------------------------------------------------------- timeline

(defn record-text
  "A one-line reading of any dated record, with its service and source."
  [x]
  (case (:record/type x)
    "finding" {:kind (:finding/kind x) :text (:finding/text x) :service (:finding/service x) :source (:finding/source x)}
    "sentiment-score" {:kind "sentiment" :text (str "score " (:sentiment/score x) " over " (:sentiment/sample x) " posts")
                       :service (:sentiment/service x)}
    "sentiment-estimate" {:kind "estimate" :text (str "settled value " (:estimate/value x) " after " (:estimate/ticks x) " ticks")
                          :service "chair"}
    "thesis" {:kind "thesis" :text (str (:thesis/position x) " (" (:thesis/conviction x) "): " (:thesis/rationale x))
              :service (:thesis/author x)}
    "proposal" {:kind "proposal" :text (:proposal/question x) :service "chair"}
    "ballot" {:kind "ballot" :text (str (:ballot/option x) " on " (:ballot/proposal x)) :service (:ballot/voter x)}
    "decision" {:kind "decision" :text (str (:decision/winner x) " " (:decision/tally x)) :service "vote"}
    "approval" {:kind "approval" :text (str (:approval/decision-id x) " approved") :service (:approval/approved-by x)}
    "fill" {:kind "fill" :text (str (:fill/side x) " " (:fill/quantity x) " @ " (:fill/price x)) :service (:fill/filled-by x)}
    "position" {:kind "position" :text (str (:position/quantity x) " shares, " (:position/fills x) " fills, notional " (:position/notional x))
                :service (:position/last-fill-by x)}
    "dossier" {:kind "dossier" :text (str "dossier, " (count (str (:dossier/markdown x))) " chars") :service (:dossier/author x)}
    "deck" {:kind "deck" :text (str "deck, " (count (str (:deck/markdown x))) " chars") :service "claude"}
    "chart" {:kind "chart" :text (:chart/title x) :service "gpt"}
    "inquiry" {:kind "inquiry" :text (:inquiry/question x) :service (:inquiry/opened-by x)}
    "inquiry-closed" {:kind "closed" :text (str (:closed/outcome x) ": " (:closed/summary x)) :service "chair"}
    "evidence-expected" {:kind "expected" :text (str (:expected/services x) " services: " (:expected/service-names x)) :service "chair"}
    "service-done" {:kind "done" :text (str (:done/service x) " reported " (:done/findings x) " findings") :service (:done/service x)}
    {:kind (:record/type x) :text ""}))

(defn timeline [db ticker]
  (->> (records-about db ticker)
       (remove #(= "entity-seen" (:record/type %)))
       (sort-by (comp millis :prov/as-of))))

;; ------------------------------------------------------------------ graph

(defn relations [db]
  (map #(d/entity db %) (d/q '[:find [?r ...] :where [?r :relation/predicate _]] db)))

(defn entity-graph
  "Nodes (entity entities) and relations for a ticker (nil = everything):
  the ticker, every entity its findings are about, and two hops of relations out."
  [db ticker]
  (let [rels (relations db)
        ends (fn [r] [(:db/id (:relation/subject r)) (:db/id (:relation/object r))])
        seed (if ticker
               (into (if-let [t (ticker-eid db ticker)] #{t} #{})
                     (d/q '[:find [?a ...] :in $ ?t :where [?f :finding/ticker ?t] [?f :finding/about ?a]] db ticker))
               (into (set (mapcat ends rels))
                     (d/q '[:find [?a ...] :where [_ :finding/about ?a]] db)))
        grow (fn [ids] (into ids (mapcat (fn [r] (let [[s o] (ends r)] (when (or (ids s) (ids o)) [s o]))) rels)))
        ids (if ticker (-> seed grow grow) seed)]
    {:nodes (sort-by :entity/key (map #(d/entity db %) ids))
     :edges (filter (fn [r] (let [[s o] (ends r)] (and (ids s) (ids o)))) rels)}))

(defn entity-detail
  "Facts, relations and findings about one entity."
  [db eid]
  (let [e (d/entity db eid)]
    {:entity e
     :facts (sort-by (juxt :fact/attribute (comp millis :fact/as-of)) (:entity/fact e))
     :relations (filter (fn [r] (or (= eid (:db/id (:relation/subject r))) (= eid (:db/id (:relation/object r)))))
                        (relations db))
     :findings (->> (d/q '[:find [?f ...] :in $ ?e :where [?f :finding/about ?e]] db eid)
                    (map #(d/entity db %))
                    (sort-by (comp millis :prov/as-of)))}))

(defn entities
  "Every entity with its fact, relation and finding counts."
  [db]
  (let [rel-counts (frequencies (mapcat (fn [r] [(:db/id (:relation/subject r)) (:db/id (:relation/object r))]) (relations db)))
        finding-counts (frequencies (d/q '[:find [?a ...] :where [_ :finding/about ?a]] db))]
    (->> (d/q '[:find [?e ...] :where [?e :entity/key _]] db)
         (map #(d/entity db %))
         (map (fn [e] {:entity e :facts (count (:entity/fact e))
                       :relations (get rel-counts (:db/id e) 0) :findings (get finding-counts (:db/id e) 0)}))
         (sort-by (juxt (comp :entity/kind :entity) (comp :entity/name :entity))))))
