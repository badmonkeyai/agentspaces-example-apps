(ns superfriends.ui.api
  "fetch/post against the graph peer: the db as transit, JSON for the rest."
  (:require [datascript.transit :as dt]))

(defn read-transit [s] (dt/read-transit-str s))

(defn- check [r]
  (if (.-ok r) r (throw (js/Error. (str (.-status r) " " (.-url r))))))

(defn fetch-db
  "GET /api/db -> a promise of the DataScript db value."
  []
  (-> (js/fetch "/api/db") (.then check) (.then #(.text %)) (.then read-transit)))

(defn get-json [url]
  (-> (js/fetch url) (.then check) (.then #(.json %)) (.then #(js->clj % :keywordize-keys true))))

(defn- unwrap [r]
  (.then (.json r)
         (fn [j]
           (let [m (js->clj j :keywordize-keys true)]
             (if (.-ok r)
               m
               (throw (js/Error. (or (:error m) (str (.-status r))))))))))

(defn post-json
  "POST a map as JSON; rejects with the server's error message when the status is not ok."
  [url m]
  (.then (js/fetch url #js {:method "POST"
                            :headers #js {"Content-Type" "application/json"}
                            :body (js/JSON.stringify (clj->js m))})
         unwrap))
