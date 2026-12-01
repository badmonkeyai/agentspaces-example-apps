(ns superfriends.ui.views.timeline
  (:require [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(defn view []
  (let [db @state/db
        ticker (:ticker @state/ui)
        rows (q/timeline db ticker)]
    [:div
     [:div.toolbar [c/ticker-select db ticker #(swap! state/ui assoc :ticker %)]
      [:span.muted (count rows) " dated records"]]
     [c/table ["as of" "kind" "text" "service" "source" "inquiry"]
      (for [x rows :let [{:keys [kind text service source]} (q/record-text x)]]
        [[c/when-str (:prov/as-of x)] [:span.tag kind] text service [c/source-link source] (:record/inquiry x)])]]))
