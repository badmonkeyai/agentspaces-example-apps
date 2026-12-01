(ns superfriends.ui.views.ask
  "Open inquiries like a chat and watch each unfold from the mirror."
  (:require [clojure.string :as str]
            [reagent.core :as r]
            [superfriends.ui.api :as api]
            [superfriends.ui.q :as q]
            [superfriends.ui.state :as state]
            [superfriends.ui.views.common :as c]))

(defonce form (r/atom {:ticker "ACME" :question "" :busy false :error nil}))

(defn- open! []
  (let [{:keys [ticker question]} @form]
    (swap! form assoc :busy true :error nil)
    (-> (api/post-json "/api/inquiries" {:ticker ticker :question question :maxAgeMinutes 360})
        (.then (fn [{:keys [inquiryId]}]
                 (swap! state/ui update :opened conj inquiryId)
                 (swap! form assoc :busy false :question "")))
        (.catch #(swap! form assoc :busy false :error (str %))))))

(defn- approve! [id]
  (-> (api/post-json "/api/approvals" {:inquiryId id})
      (.catch #(js/alert (str "approval failed: " %)))))

(defn- ask-form []
  (let [{:keys [ticker question busy error]} @form]
    [:div.ask-form
     [:input {:value ticker :placeholder "ticker" :on-change #(swap! form assoc :ticker (.. % -target -value))}]
     [:textarea {:value question :placeholder "What would you like the hall to look into?" :rows 2
                 :on-change #(swap! form assoc :question (.. % -target -value))}]
     [:button {:disabled (or busy (str/blank? ticker)) :on-click open!} (if busy "opening…" "Open inquiry")]
     (when error [:span.error error])]))

(defn- services [expected done]
  [:div.services
   (for [s (distinct (concat expected done))]
     ^{:key s} [:span.tag {:class (if (done s) "done" "pending")} (if (done s) "✓ " "… ") s])
   (when (empty? expected) [:span.muted "waiting for the chair"])])

(defn- card [db inq]
  (let [{:keys [id inquiry expected done findings theses estimate ballots decision tally approval fills position dossier closed]}
        (q/inquiry-summary db inq)
        mine ((:opened @state/ui) id)]
    [:div.card {:class (when mine "mine")}
     [:div.card-head [:b id] " " [:span.tag (-> inquiry :about/ticker :entity/name)]
      " opened by " (:inquiry/opened-by inquiry) " " [c/when-str (:prov/as-of inquiry)]
      (when mine [:span.tag.mine "this session"])
      (when closed [:span.tag.closed (:closed/outcome closed)])]
     [:p.question (:inquiry/question inquiry)]
     [:div.row [:span.label "services"] [services expected done]]
     [:div.row [:span.label "findings"] [:b findings]
      (when estimate [:span.muted "  sentiment " (.toFixed (:estimate/value estimate) 3) " after " (:estimate/ticks estimate) " ticks"])]
     [:div.row [:span.label "theses"]
      (if (seq theses)
        [:ul.theses (for [t theses]
                      ^{:key (:db/id t)} [:li [:b (:thesis/author t)] " " [:span.tag {:class (:thesis/position t)} (:thesis/position t)]
                                          " " (:thesis/conviction t) " — " (:thesis/rationale t)])]
        [:span.muted "none yet"])]
     [:div.row [:span.label "decision"]
      (if decision
        [:span [:b (:decision/winner decision)] " " (pr-str tally)
         [:span.muted " ballots: " (str/join ", " (map #(str (:ballot/voter %) "=" (:ballot/option %)) ballots))]]
        [:span.muted (if (seq ballots) (str (count ballots) " ballots in") "no vote yet")])]
     [:div.row [:span.label "approval"]
      (cond approval [:span "approved by " [:b (:approval/approved-by approval)] " " [c/when-str (:prov/as-of approval)]]
            decision [:button.approve {:on-click #(approve! id)} "Approve " (:decision/winner decision)]
            :else [:span.muted "-"])]
     [:div.row [:span.label "position"]
      (if position
        [:span (:position/quantity position) " shares over " (:position/fills position) " fills, notional "
         (:position/notional position) ", last fill by " (:position/last-fill-by position)
         (when (seq fills) [:span.muted " (" (count fills) " fills this inquiry)"])]
        [:span.muted "-"])]
     [:div.row [:span.label "dossier"]
      (if dossier
        [:a {:href "#" :on-click (fn [e] (.preventDefault e) (state/go! :dossiers :dossier (:db/id dossier)))}
         "by " (:dossier/author dossier) " " (q/iso (:prov/as-of dossier))]
        [:span.muted "-"])]]))

(defn view []
  (let [db @state/db
        inquiries (q/records db "inquiry")]
    [:div.ask
     [ask-form]
     (if (seq inquiries)
       (for [inq inquiries] ^{:key (:db/id inq)} [card db inq])
       [:p.muted "No inquiries in the hall yet. Open one above."])]))
