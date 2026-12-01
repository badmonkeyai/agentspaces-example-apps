(ns superfriends.graph.watch
  "Watch: subscriptions on the hall's spaces plus a replay on start, feeding the
  DataScript conn. A written (or reappeared) entry is transacted once, keyed by
  its entry id; an expired entry's facts are retracted. Taken and completed
  entries are kept: a Fill the planner's reduce consumes at once is still a
  dated fact the fleet saw.

  The two entry-metadata calls (Space.readAllEntries, SpaceEvent.details) are
  made by interop here: they were written against agentspaces-clj 0.2.0, before
  `space/read-entries` and the `:tags`/`:details` keys of `space/notify!` existed.
  The 0.4.0 bindings in deps.edn have both, so they may be swapped for the
  library's."
  (:require [agentspaces.core :as core]
            [agentspaces.fleet :as fleet]
            [superfriends.graph.db :as db])
  (:import (ai.badmonkey.agentspaces.api.space Space Space$Entry SpaceEvent SpaceListener Subscription)
           (ai.badmonkey.agentspaces.capabilities.vote VoteCapability$Ballot
                                                        VoteCapability$Decision
                                                        VoteCapability$Proposal)
           (ai.badmonkey.agentspaces.common.hlc HlcTimestamp)
           (ai.badmonkey.agentspaces.superfriends.wire Approval Chart Deck Dossier Entity EvidenceExpected
                                                       Fill Finding Hall Inquiry InquiryClosed
                                                       PositionBook Relation SentimentEstimate
                                                       SentimentScore ServiceDone Thesis)
           (java.time Instant)))

(set! *warn-on-reflection* true)

(def watched
  "Space name -> the record classes watched there."
  {Hall/KNOWLEDGE [Finding Entity Relation ServiceDone SentimentEstimate Thesis EvidenceExpected]
   Hall/SIGNALS [SentimentScore]
   Hall/VOTES [VoteCapability$Proposal VoteCapability$Ballot VoteCapability$Decision]
   Hall/ORDERS [Fill PositionBook Approval]
   Hall/REPORTS [Dossier Deck Chart InquiryClosed]
   Hall/INQUIRIES [Inquiry]})

(def replay-limit 10000)
(def subscription-lease "365d")

(defn- entry-view
  "A Space.Entry as a map (what the newer bindings' read-entries returns); nil for nil."
  [^Space$Entry e]
  (when e
    {:value (core/from-entry (.value e))
     :entry-id (.entryId e)
     :issuer (.issuer e)
     :tags (into {} (.tags e))
     :issued (.issued e)}))

(defn read-entries
  "Every current match of `type` in `space` with its metadata."
  [^Space space ^Class type limit]
  (mapv entry-view (.readAllEntries space (core/template type) (int limit))))

(defn notify!
  "Subscribes `callback` to events on `type`; the callback receives
  {:kind :entry :entry-id :tags :details}."
  ^Subscription [^Space space ^Class type callback]
  (.notify space (core/template type)
           (reify SpaceListener
             (onEvent [_ event]
               (let [^SpaceEvent event event]
                 (callback {:kind (keyword (.toLowerCase (.name (.kind event))))
                            :entry (core/from-entry (.entry event))
                            :entry-id (.entryId event)
                            :tags (into {} (.tags event))
                            :details (entry-view (.details event))}))))
           (core/lease subscription-lease)))

(defn- issued->instant [issued]
  (when (instance? HlcTimestamp issued)
    (Instant/ofEpochMilli (.physical ^HlcTimestamp issued))))

(defn- meta-of
  "The provenance meta the db wants, from an entry's metadata view (read-entries /
  notify! :details) and its tags."
  [entry-id details tags]
  {:entry-id (str entry-id)
   :issuer (some-> (:issuer details) str)
   :tags (or tags (:tags details) {})
   :seen (or (issued->instant (:issued details)) (Instant/now))})

(defn handle-event!
  "Applies one notify! event to the conn. Returns :transacted, :retracted or :ignored."
  [conn {:keys [kind entry entry-id tags details]}]
  (case kind
    (:written :reappeared)
    (if (and entry (db/transact-entry! conn entry (meta-of entry-id details tags)))
      :transacted :ignored)
    :expired (do (db/retract-entry! conn entry-id) :retracted)
    :ignored))

(defn replay!
  "Transacts every current entry of `type` in `space`. Returns how many were new."
  [conn space type]
  (reduce (fn [n {:keys [value entry-id tags] :as view}]
            (if (and value (db/transact-entry! conn value (meta-of entry-id view tags)))
              (inc n) n))
          0
          (read-entries space type replay-limit)))

(defn- safely [f label]
  (fn [event]
    (try (f event)
         (catch Throwable t
           (.println System/err (str "graph watch " label ": " (.getMessage t)))))))

(defn watch!
  "Subscribes to every watched type (so nothing slips by), then replays what the
  spaces hold now. Returns {:subscriptions [...] :replayed n}; close them with
  `unwatch!`."
  [system conn]
  (let [subs (vec (for [[space-name types] watched
                        type types]
                    (notify! (fleet/space system space-name) type
                             (safely #(handle-event! conn %) (str space-name "/" (.getSimpleName ^Class type))))))
        replayed (reduce + (for [[space-name types] watched
                                 type types]
                             (replay! conn (fleet/space system space-name) type)))]
    {:subscriptions subs :replayed replayed}))

(defn unwatch! [{:keys [subscriptions]}]
  (doseq [^Subscription s subscriptions]
    (try (.close s) (catch Exception _))))
