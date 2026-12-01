(ns superfriends.ui.views.query
  "Datalog against the browser's mirror (not the peer's gated `datalog` asset query)."
  (:require [cljs.reader :as reader]
            [datascript.core :as d]
            [reagent.core :as r]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(def examples
  [["relations"
    "[:find ?subject ?pred ?object\n :where [?r :relation/subject ?s] [?s :entity/key ?subject]\n        [?r :relation/predicate ?pred]\n        [?r :relation/object ?o] [?o :entity/key ?object]]"]
   ["coverage per service"
    "[:find ?ticker ?service (count ?f)\n :where [?f :finding/service ?service] [?f :finding/ticker ?ticker]]"]
   ["contradicting theses"
    "[:find ?inquiry ?a ?pa ?b ?pb\n :where [?x :record/type \"thesis\"] [?x :record/inquiry ?inquiry]\n        [?x :thesis/author ?a] [?x :thesis/position ?pa]\n        [?y :record/type \"thesis\"] [?y :record/inquiry ?inquiry]\n        [?y :thesis/author ?b] [?y :thesis/position ?pb]\n        [(not= ?pa ?pb)] [(compare ?a ?b) ?c] [(neg? ?c)]]"]
   ["who voted what"
    "[:find ?inquiry ?voter ?option\n :where [?b :record/type \"ballot\"] [?b :record/inquiry ?inquiry]\n        [?b :ballot/voter ?voter] [?b :ballot/option ?option]]"]
   ["the position book"
    "[:find ?ticker ?quantity ?fills ?notional ?last-fill-by ?inquiry\n :where [?p :record/type \"position\"] [?p :about/ticker ?t] [?t :entity/name ?ticker]\n        [?p :position/quantity ?quantity] [?p :position/fills ?fills]\n        [?p :position/notional ?notional] [?p :position/last-fill-by ?last-fill-by]\n        [?p :record/inquiry ?inquiry]]"]])

(defonce box (r/atom {:text (second (first examples)) :result nil :error nil}))

(defn- columns [query]
  (let [find (if (map? query) (:find query) (->> query (drop-while #(not= :find %)) rest (take-while #(not (keyword? %)))))]
    (map (fn [x] (if (symbol? x) (subs (str x) 1) (pr-str x))) find)))

(defn- run-query! []
  (let [{:keys [text]} @box]
    (try
      (let [query (reader/read-string text)
            result (d/q query @state/db)
            rows (cond (set? result) (sort-by pr-str result)
                       (sequential? result) result
                       :else [[result]])]
        (swap! box assoc :error nil
               :result {:columns (columns query)
                        :rows (map #(if (sequential? %) % [%]) rows)}))
      (catch :default e (swap! box assoc :error (str (or (.-message e) e)) :result nil)))))

(defn view []
  (let [{:keys [text result error]} @box]
    [:div
     [:div.toolbar
      (for [[label q] examples]
        ^{:key label} [:button.small {:on-click #(swap! box assoc :text q)} label])]
     [:textarea.query {:value text :rows 8 :spell-check false :on-change #(swap! box assoc :text (.. % -target -value))}]
     [:div.toolbar [:button {:on-click run-query!} "Run"]
      (when result [:span.muted (count (:rows result)) " rows"])
      (when error [:span.error error])]
     (when result
       [c/table (:columns result)
        (for [row (:rows result)]
          (for [cell row] (if (string? cell) cell (pr-str cell))))])]))
