(ns superfriends.ui.state
  "One DataScript conn mirroring the peer's db (fetched whole, then kept current
  by the /api/stream events), a reagent atom holding the current db value for
  the views, and one for UI state."
  (:require [datascript.core :as d]
            [reagent.core :as r]
            [superfriends.ui.api :as api]))

(defonce conn (d/create-conn {}))
(defonce db (r/atom @conn))
(defonce ui (r/atom {:view :ask :ticker "ACME" :stream :connecting :health nil
                     :console "http://localhost:7890/" :opened #{} :selected {}}))

(defonce ^:private source (atom nil))
(defonce ^:private pending (atom nil))   ; events buffered while the snapshot loads

(d/listen! conn :mirror (fn [{:keys [db-after]}] (reset! db db-after)))

(declare connect!)

(defn- apply-ops! [ops]
  (try (d/transact! conn ops)
       (catch :default e
         (js/console.error "mirror transact failed; refetching" e)
         (set! (.-onerror @source) nil)
         (.close @source)
         (js/setTimeout connect! 500))))

(defn- reconnect-later! [ms]
  (swap! ui assoc :stream :reconnecting)
  (js/setTimeout connect! ms))

(defn connect!
  "Opens the stream (buffering its events), fetches the whole db, installs it,
  then applies the buffer and goes live. Any error reconnects with a full refetch."
  []
  (when-let [s @source] (set! (.-onerror s) nil) (.close s))
  (reset! pending [])
  (swap! ui assoc :stream :loading)
  (let [es (js/EventSource. "/api/stream")]
    (reset! source es)
    (.addEventListener es "tx"
                       (fn [e]
                         (let [ops (:tx-data (api/read-transit (.-data e)))]
                           (if-let [buffer @pending]
                             (reset! pending (conj buffer ops))
                             (apply-ops! ops)))))
    (set! (.-onerror es) (fn [_] (.close es) (reconnect-later! 2000)))
    (-> (api/fetch-db)
        (.then (fn [value]
                 (d/reset-conn! conn value)
                 (let [buffer @pending]
                   (reset! pending nil)
                   (doseq [ops buffer] (apply-ops! ops)))
                 (swap! ui assoc :stream :live)))
        (.catch (fn [e]
                  (js/console.error "db fetch failed" e)
                  (.close es)
                  (reconnect-later! 3000))))))

(defn poll-health! []
  (let [tick (fn [] (-> (api/get-json "/api/health")
                        (.then #(swap! ui assoc :health %))
                        (.catch #(swap! ui assoc :health nil))))]
    (tick)
    (js/setInterval tick 10000)))

(def ^:private view-names #{"ask" "timeline" "graph" "entities" "dossiers" "query"})

(defn configure!
  "The console link: ?console=... beats the root element's data-console. ?view=timeline
  and ?ticker=NIMBUS deep-link a view and a ticker (bookmarks, screenshots)."
  [root]
  (let [params (js/URLSearchParams. js/window.location.search)
        param (.get params "console")
        attr (.getAttribute root "data-console")
        view (.get params "view")
        ticker (.get params "ticker")]
    (swap! ui assoc :console (or (not-empty param) (not-empty attr) "http://localhost:7890/"))
    (when (contains? view-names view)
      (swap! ui assoc :view (keyword view)))
    (when (not-empty ticker)
      (swap! ui assoc :ticker (.toUpperCase ticker)))))

(defn go! [view & {:as selection}]
  (swap! ui #(-> % (assoc :view view) (update :selected merge selection))))
