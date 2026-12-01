(ns superfriends.ui.views.common
  "Small shared pieces: links, tables, the entity panel."
  (:require [clojure.string :as str]
            [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]))

(defn source-link [s]
  (let [s (str s)]
    (cond (str/blank? s) [:span.muted "-"]
          (re-find #"^https?://" s) [:a {:href s :target "_blank" :rel "noreferrer"} (str/replace s #"^https?://" "")]
          :else [:span s])))

(defn when-str [d] [:span.when (q/iso d)])

(defn table [columns rows]
  [:table.grid
   [:thead [:tr (for [c columns] ^{:key c} [:th c])]]
   [:tbody (for [[i row] (map-indexed vector rows)]
             ^{:key i} [:tr (for [[j cell] (map-indexed vector row)] ^{:key j} [:td cell])])]])

(defn kind-class [kind] (str "kind kind-" (or kind "other")))

(defn entity-link [e]
  [:a.entity {:href "#" :on-click (fn [ev] (.preventDefault ev) (state/go! :entities :entity (:db/id e)))}
   [:span {:class (kind-class (:entity/kind e))} (:entity/kind e)] " " (:entity/name e)])

(defn ticker-select [db value on-change & [all?]]
  [:select {:value (or value "") :on-change #(on-change (.. % -target -value))}
   (when all? [:option {:value ""} "all tickers"])
   (for [t (q/tickers db)] ^{:key t} [:option {:value t} t])])

(defn entity-panel
  "Facts with sources, relations, and the findings about one entity."
  [db eid]
  (let [{:keys [entity facts relations findings]} (q/entity-detail db eid)]
    [:div.panel
     [:h3 [:span {:class (kind-class (:entity/kind entity))} (:entity/kind entity)] " " (:entity/name entity)]
     [:h4 (count facts) " facts"]
     (if (seq facts)
       [table ["attribute" "value" "source" "as of"]
        (for [f facts] [(:fact/attribute f) (:fact/value f) [source-link (:fact/source f)] [when-str (:fact/as-of f)]])]
       [:p.muted "no facts"])
     [:h4 (count relations) " relations"]
     (if (seq relations)
       [table ["subject" "predicate" "object" "confidence" "source"]
        (for [r relations] [[entity-link (:relation/subject r)] (:relation/predicate r) [entity-link (:relation/object r)]
                            (:relation/confidence r) [source-link (:relation/source r)]])]
       [:p.muted "no relations"])
     [:h4 (count findings) " findings"]
     (for [f findings]
       ^{:key (:db/id f)}
       [:div.finding [:span.tag (:finding/kind f)] [:span.tag (:finding/service f)] " " (:finding/text f)
        " " [source-link (:finding/source f)] " " [when-str (:prov/as-of f)]])]))
