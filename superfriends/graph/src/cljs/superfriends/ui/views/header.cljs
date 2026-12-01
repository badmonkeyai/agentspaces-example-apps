(ns superfriends.ui.views.header
  (:require [superfriends.ui.state :as state]))

(def views [[:ask "Ask"] [:timeline "Timeline"] [:graph "Graph"] [:entities "Entities"]
            [:dossiers "Dossiers"] [:query "Query"]])

(defn header []
  (let [{:keys [health stream console]} @state/ui
        datoms (count @state/db)]
    [:header
     [:span.brand "superfriends " [:b "graph"]]
     [:span.stat "peer " [:code (let [p (str (:peer health))] (if (> (count p) 14) (str (subs p 0 14) "…") (if (empty? p) "?" p)))]]
     [:span.stat "members " [:b (or (:members health) "?")]]
     [:span.stat "datoms " [:b datoms] (when health [:span.muted " (server " (:datoms health) ")"])]
     [:span.stat {:class (str "stream stream-" (name stream))} [:i] (name stream)]
     [:a.console {:href console :target "_blank" :rel "noreferrer"} "planner console"]]))

(defn nav []
  (let [current (:view @state/ui)]
    [:nav
     (for [[k label] views]
       ^{:key k} [:a {:href "#" :class (when (= k current) "active")
                      :on-click (fn [e] (.preventDefault e) (state/go! k))} label])]))
