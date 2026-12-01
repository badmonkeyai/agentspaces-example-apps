(ns superfriends.ui.views.dossiers
  "Dossiers rendered from Markdown, with the inquiry's deck and chart when present."
  (:require ["marked" :refer [marked]]
            [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(defn- html [s] [:div.markdown {:dangerouslySetInnerHTML {:__html (.parse marked (str s))}}])

(defn view []
  (let [db @state/db
        dossiers (q/records db "dossier")
        chosen (or (get-in @state/ui [:selected :dossier]) (:db/id (first dossiers)))
        dossier (when chosen (datascript.core/entity db chosen))
        id (:record/inquiry dossier)
        deck (last (q/by-inquiry db "deck" id))
        chart (last (q/by-inquiry db "chart" id))]
    [:div.split
     [:div
      [:div.toolbar [:span.muted (count dossiers) " dossiers"]]
      [:ul.list
       (for [d dossiers]
         ^{:key (:db/id d)}
         [:li {:class (when (= chosen (:db/id d)) "chosen")
               :on-click #(swap! state/ui assoc-in [:selected :dossier] (:db/id d))}
          [:b (-> d :about/ticker :entity/name)] " " (:record/inquiry d) [:br]
          [:span.muted "by " (:dossier/author d) " " (q/iso (:prov/as-of d))]])]]
     (if (:dossier/markdown dossier)
       [:div.panel
        [html (:dossier/markdown dossier)]
        (when chart [:div [:h3 "Chart: " (:chart/title chart)]
                     [:div.chart {:dangerouslySetInnerHTML {:__html (:chart/svg chart)}}]])
        (when deck [:div [:h3 "Deck"] [html (:deck/markdown deck)]])
        [:p.muted "findings cited: " (count (or (q/edn (:dossier/finding-ids dossier)) []))]]
       [:div.panel.muted "No dossier selected."])]))
