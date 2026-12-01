(ns superfriends.ui.core
  "Mounts the app, connects the mirror, polls health."
  (:require [reagent.dom.client :as rdc]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.ask :as ask]
            [superfriends.ui.views.dossiers :as dossiers]
            [superfriends.ui.views.entities :as entities]
            [superfriends.ui.views.graph :as graph]
            [superfriends.ui.views.header :as header]
            [superfriends.ui.views.query :as query]
            [superfriends.ui.views.timeline :as timeline]))

(defn app []
  (let [view (:view @state/ui)]
    [:div.app
     [header/header]
     [:div.body
      [header/nav]
      [:main
       (case view
         :ask [ask/view]
         :timeline [timeline/view]
         :graph [graph/view]
         :entities [entities/view]
         :dossiers [dossiers/view]
         :query [query/view]
         [ask/view])]]]))

(defonce root (atom nil))

(defn mount! []
  (let [el (js/document.getElementById "app")]
    (when-not @root (reset! root (rdc/create-root el)))
    (rdc/render @root [app])))

(defn reload! [] (mount!))

(defn init! []
  (state/configure! (js/document.getElementById "app"))
  (state/connect!)
  (state/poll-health!)
  (mount!))
