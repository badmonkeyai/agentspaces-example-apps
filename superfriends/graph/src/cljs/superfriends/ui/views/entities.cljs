(ns superfriends.ui.views.entities
  (:require [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(defn view []
  (let [db @state/db
        chosen (get-in @state/ui [:selected :entity])
        rows (q/entities db)]
    [:div.split
     [:div
      [:div.toolbar [:span.muted (count rows) " entities"]]
      [:table.grid
       [:thead [:tr [:th "kind"] [:th "name"] [:th "facts"] [:th "relations"] [:th "findings"]]]
       [:tbody
        (for [{:keys [entity facts relations findings]} rows]
          ^{:key (:db/id entity)}
          [:tr {:class (when (= chosen (:db/id entity)) "chosen")
                :on-click #(swap! state/ui assoc-in [:selected :entity] (:db/id entity))}
           [:td [:span {:class (c/kind-class (:entity/kind entity))} (:entity/kind entity)]]
           [:td (:entity/name entity)] [:td facts] [:td relations] [:td findings]])]]]
     (if (and chosen (:entity/key (datascript.core/entity db chosen)))
       [c/entity-panel db chosen]
       [:div.panel.muted "Click an entity to drill down."])]))
