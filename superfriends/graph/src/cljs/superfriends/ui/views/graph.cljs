(ns superfriends.ui.views.graph
  "The entity graph for a ticker (or all), force-laid, click a node for its facts."
  (:require [superfriends.ui.graph :as force]
            [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(def width 900)
(def height 560)

(def layouts (atom {}))   ; [ticker node-ids edge-ids] -> positions, so re-renders do not re-run the layout

(defn- positions [ticker nodes edges]
  (let [key [ticker (map :db/id nodes) (map :db/id edges)]]
    (or (get @layouts key)
        (let [pos (force/layout (map :db/id nodes)
                                (map (fn [r] [(:db/id (:relation/subject r)) (:db/id (:relation/object r))]) edges)
                                {:width width :height height})]
          (reset! layouts {key pos})
          pos))))

(defn view []
  (let [db @state/db
        {:keys [graph-ticker selected]} @state/ui
        ticker (if (nil? graph-ticker) (:ticker @state/ui) (not-empty graph-ticker))
        {:keys [nodes edges]} (q/entity-graph db ticker)
        pos (positions ticker nodes edges)
        chosen (:node selected)]
    [:div
     [:div.toolbar [c/ticker-select db (or ticker "") #(swap! state/ui assoc :graph-ticker %) true]
      [:span.muted (count nodes) " entities, " (count edges) " relations"]]
     [:div.split
      [:svg.graph {:viewBox (str "0 0 " width " " height) :preserveAspectRatio "xMidYMid meet"}
       (for [r edges
             :let [[x1 y1] (pos (:db/id (:relation/subject r))) [x2 y2] (pos (:db/id (:relation/object r)))]
             :when (and x1 x2)]
         ^{:key (:db/id r)}
         [:g.edge [:line {:x1 x1 :y1 y1 :x2 x2 :y2 y2}]
          [:text {:x (/ (+ x1 x2) 2) :y (- (/ (+ y1 y2) 2) 3)} (:relation/predicate r)]])
       (for [n nodes :let [[x y] (pos (:db/id n))] :when x]
         ^{:key (:db/id n)}
         [:g.node {:class (str (c/kind-class (:entity/kind n)) (when (= chosen (:db/id n)) " chosen"))
                   :on-click #(swap! state/ui assoc-in [:selected :node] (:db/id n))}
          [:circle {:cx x :cy y :r (if (= "ticker" (:entity/kind n)) 14 10)}]
          [:text {:x (+ x 14) :y (+ y 4)} (:entity/name n)]])]
      (if (and chosen (some #(= chosen (:db/id %)) nodes))
        [c/entity-panel db chosen]
        [:div.panel.muted "Click a node to see its facts, relations and findings."])]]))
