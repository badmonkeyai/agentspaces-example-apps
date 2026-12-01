(ns superfriends.graph.db
  "The DataScript side of the graph peer: the schema (resources/schema.edn), one
  transact function per wire record, and the retraction that follows a lease
  expiry. Every entity transacted here carries provenance: the space entry id,
  the issuing agent, and the record's asOf (or the moment it was seen).

  Entities are keyed by :entity/key \"kind:name\"; relations, findings and the
  dated facts (theses, sentiment, ballots, decisions, fills, dossiers, ...) are
  their own entities linked to the ticker entity \"ticker:<T>\" and, when known,
  the company entity (:about/ticker, :about/company)."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [datascript.core :as d]
            [agentspaces.core :as core]
            [agentspaces.datascript :as pdt-ds])
  (:import (ai.badmonkey.agentspaces.capabilities.vote VoteCapability$Ballot
                                                        VoteCapability$Decision
                                                        VoteCapability$Proposal)
           (ai.badmonkey.agentspaces.superfriends.wire Approval Chart Deck Dossier Entity EvidenceExpected
                                                       Fill Finding Inquiry InquiryClosed PositionBook
                                                       Relation SentimentEstimate SentimentScore
                                                       ServiceDone Thesis)
           (java.time Instant)
           (java.util UUID)))

(set! *warn-on-reflection* true)

;; ------------------------------------------------------------------ schema

(def schema
  "The schema from resources/schema.edn."
  (edn/read-string (slurp (io/resource "schema.edn"))))

(defn create-conn
  "A fresh, empty DataScript connection over the schema, in memory (the tests' conn)."
  []
  (d/create-conn schema))

(def ref-name
  "The db ref the graph's database lives on (PDT 2 phase 2, P2-D-07)."
  "graph")

(defn open-conn
  "The graph's DataScript conn on the db ref `graph` of the system's ref space:
  the transact functions and queries below run on it unchanged, and a restart
  reads the database back from the ref instead of replaying the spaces. Instants
  read back as java.time.Instant, the type the transact functions write.
  `await-head` is how long the open waits for the ref's head to arrive."
  [system ref-space await-head]
  (pdt-ds/datascript-conn system ref-space ref-name schema {:instant :instant :await-head await-head}))

;; The record types that are dated facts about a ticker, in the timeline.
(def timeline-types
  #{"finding" "sentiment-score" "sentiment-estimate" "thesis" "ballot" "decision" "fill"})

;; ----------------------------------------------------------------- helpers

(defn entity-key
  "The identity of an entity node: \"kind:name\"."
  [kind name]
  (str kind ":" name))

(defn parse-key
  "\"kind:name\" -> [kind name]; nil when there is no colon."
  [k]
  (when-let [i (and k (str/index-of k ":"))]
    [(subs k 0 i) (subs k (inc i))]))

(defn- blank->nil [s]
  (when (and s (not (str/blank? (str s)))) (str s)))

(defn- ->m
  "A nested Java record (Ref, Source) or map as a Clojure map."
  [x]
  (if (map? x) x (core/from-entry x)))

(defn source-str
  "One Source as a string: its URL, else its title, else the entry it was read from."
  [s]
  (let [{:keys [url title entryId]} (->m s)]
    (or (blank->nil url) (blank->nil title) (blank->nil entryId) "")))

(defn- sources-edn [sources]
  (pr-str (mapv (fn [s] (let [{:keys [url title entryId]} (->m s)]
                          {:url (str url) :title (str title) :entry-id (str entryId)}))
                (or sources []))))

(defn- first-source [sources]
  (if (seq sources) (source-str (first sources)) ""))

(defn- entity-map [kind name]
  {:entity/key (entity-key kind name) :entity/kind kind :entity/name name})

(defn- ref-of [kind name] [:entity/key (entity-key kind name)])

(defn- prov
  "The provenance attributes of one transacted entity."
  [{:keys [entry-id issuer]} as-of]
  (cond-> {:prov/entry-id (str (or entry-id (UUID/randomUUID)))
           :prov/as-of (or as-of (Instant/now))}
    issuer (assoc :prov/issuer (str issuer))))

(defn- as-of-or-seen [as-of {:keys [seen]}]
  (or as-of seen (Instant/now)))

(defn- tag-ticker [{:keys [tags]}]
  (blank->nil (get tags "ticker")))

(defn- tag-inquiry [{:keys [tags]}]
  (blank->nil (get tags "inquiry")))

(defn company-for-ticker
  "The company entity id known for a ticker, if any: one that shares a finding's
  `about` with the ticker, or is related to it by a relation."
  [db ticker]
  (when-let [t (d/entid db (ref-of "ticker" ticker))]
    (or (d/q '[:find ?c . :in $ ?t :where
               [?f :finding/about ?t] [?f :finding/about ?c] [?c :entity/kind "company"]] db t)
        (d/q '[:find ?c . :in $ ?t :where
               (or (and [?r :relation/subject ?t] [?r :relation/object ?c])
                   (and [?r :relation/object ?t] [?r :relation/subject ?c]))
               [?c :entity/kind "company"]] db t)
        (d/q '[:find ?c . :in $ ?t :where
               [?x :about/ticker ?t] [?x :about/company ?c]] db t))))

(defn- ticker-links
  "The :about/ticker and :about/company links of a dated record; both the ticker
  entity map (for upsert) and the attributes."
  [db ticker company-eid]
  (let [ticker (blank->nil ticker)]
    (cond-> {:tx [] :attrs {}}
      ticker (-> (update :tx conj (entity-map "ticker" ticker))
                 (update :attrs assoc :about/ticker (ref-of "ticker" ticker)))
      (and ticker company-eid) (update :attrs assoc :about/company company-eid)
      (and ticker (nil? company-eid))
      (as-> m (if-let [c (company-for-ticker db ticker)] (update m :attrs assoc :about/company c) m)))))

(def derived-source "graph:derived")

(defn- derived-ticker-edge
  "The derived relation company --ticker--> ticker, supported by `meta`'s entry id.
  Upserted by :relation/key, so many findings share one edge."
  [company-name ticker as-of meta]
  (when (and (blank->nil company-name) (blank->nil ticker))
    {:relation/key (str (entity-key "company" company-name) "|ticker|" (entity-key "ticker" ticker))
     :record/type "relation"
     :relation/subject (ref-of "company" company-name)
     :relation/predicate "ticker"
     :relation/object (ref-of "ticker" ticker)
     :relation/confidence 1.0
     :relation/source derived-source
     :relation/as-of as-of
     :relation/service "graph"
     :relation/supported-by (str (or (:entry-id meta) (UUID/randomUUID)))}))

(defn seen?
  "Whether an entry id has already been transacted."
  [db entry-id]
  (some? (d/q '[:find ?e . :in $ ?id :where [?e :prov/entry-id ?id]] db (str entry-id))))

(defn- dated
  "Transacts one dated record: upserts the ticker entity, links it, and stamps provenance."
  [conn record-type inquiry ticker as-of meta attrs]
  (let [db @conn
        {:keys [tx] links :attrs} (ticker-links db ticker nil)]
    (d/transact! conn
                 (conj tx (merge {:db/id -1 :record/type record-type}
                                 (when (blank->nil inquiry) {:record/inquiry (str inquiry)})
                                 links attrs (prov meta as-of))))))

;; ------------------------------------------------------------- transactors

(defn transact-finding!
  [conn finding meta]
  (let [{:keys [inquiryId service ticker kind text about sources confidence asOf]} (->m finding)
        refs (mapv ->m about)
        refs (if (some #(and (= "ticker" (:kind %)) (= ticker (:name %))) refs)
               refs
               (conj refs {:kind "ticker" :name ticker}))
        company (some #(when (= "company" (:kind %)) %) refs)
        db @conn
        {:keys [tx] links :attrs} (ticker-links db ticker (when company (ref-of "company" (:name company))))]
    (d/transact! conn
                 (-> tx
                     (into (map #(entity-map (:kind %) (:name %))) refs)
                     (conj (merge {:db/id -1
                                   :record/type "finding"
                                   :record/inquiry (str inquiryId)
                                   :finding/inquiry (str inquiryId)
                                   :finding/service (str service)
                                   :finding/ticker (str ticker)
                                   :finding/kind (str kind)
                                   :finding/text (str text)
                                   :finding/about (mapv #(ref-of (:kind %) (:name %)) refs)
                                   :finding/source (first-source sources)
                                   :finding/sources (sources-edn sources)
                                   :finding/confidence (double (or confidence 0.0))
                                   :finding/as-of (as-of-or-seen asOf meta)}
                                  links
                                  (prov meta (as-of-or-seen asOf meta))))
                     (into (some-> (derived-ticker-edge (:name company) ticker (as-of-or-seen asOf meta) meta)
                                   vector))))))

(defn transact-entity!
  "Upserts the entity node and adds each fact as a dated, sourced component."
  [conn entity meta]
  (let [{:keys [inquiryId kind name facts sources asOf]} (->m entity)
        as-of (as-of-or-seen asOf meta)
        source (first-source sources)
        ticker (tag-ticker meta)
        fact-maps (mapv (fn [[a v]]
                          (merge {:fact/attribute (str a) :fact/value (str v)
                                  :fact/source source :fact/as-of as-of
                                  :record/type "fact"}
                                 (when (blank->nil inquiryId) {:record/inquiry (str inquiryId)})
                                 (prov meta as-of)))
                        (or facts {}))
        node (cond-> (entity-map kind name)
               (seq fact-maps) (assoc :entity/fact fact-maps))]
    (d/transact! conn
                 (cond-> [node]
                   ;; a company entity seen under a ticker tag is that ticker's company
                   (and ticker (= "company" kind))
                   (into [(entity-map "ticker" ticker)
                          (merge {:db/id -2 :record/type "entity-seen"
                                  :about/ticker (ref-of "ticker" ticker)
                                  :about/company (ref-of "company" name)}
                                 (when (blank->nil inquiryId) {:record/inquiry (str inquiryId)})
                                 (prov meta as-of))
                          (derived-ticker-edge name ticker as-of meta)])))))

(defn transact-relation!
  [conn relation meta]
  (let [{:keys [inquiryId service subject predicate object sources confidence asOf]} (->m relation)
        s (->m subject) o (->m object)
        as-of (as-of-or-seen asOf meta)
        ticker (or (when (= "ticker" (:kind s)) (:name s))
                   (when (= "ticker" (:kind o)) (:name o))
                   (tag-ticker meta))
        company (or (when (= "company" (:kind s)) (ref-of "company" (:name s)))
                    (when (= "company" (:kind o)) (ref-of "company" (:name o))))
        db @conn
        {:keys [tx] links :attrs} (ticker-links db ticker company)]
    (d/transact! conn
                 (into tx
                       [(entity-map (:kind s) (:name s))
                        (entity-map (:kind o) (:name o))
                        (merge {:db/id -1
                                :record/type "relation"
                                :relation/subject (ref-of (:kind s) (:name s))
                                :relation/predicate (str predicate)
                                :relation/object (ref-of (:kind o) (:name o))
                                :relation/confidence (double (or confidence 0.0))
                                :relation/source (first-source sources)
                                :relation/sources (sources-edn sources)
                                :relation/as-of as-of
                                :relation/service (str service)}
                               (when (blank->nil inquiryId) {:record/inquiry (str inquiryId)})
                               links
                               (prov meta as-of))]))))

(defn transact-service-done! [conn done meta]
  (let [{:keys [inquiryId ticker service findings asOf]} (->m done)]
    (dated conn "service-done" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:done/service (str service) :done/findings (long (or findings 0))})))

(defn transact-sentiment-score! [conn score meta]
  (let [{:keys [inquiryId ticker service score sample asOf]} (->m score)]
    (dated conn "sentiment-score" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:sentiment/service (str service) :sentiment/score (double (or score 0.0))
            :sentiment/sample (long (or sample 0))})))

(defn transact-sentiment-estimate! [conn estimate meta]
  (let [{:keys [inquiryId ticker value ticks asOf]} (->m estimate)]
    (dated conn "sentiment-estimate" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:estimate/value (double (or value 0.0)) :estimate/ticks (long (or ticks 0))})))

(defn transact-thesis! [conn thesis meta]
  (let [{:keys [inquiryId ticker author position rationale conviction citations asOf]} (->m thesis)]
    (dated conn "thesis" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:thesis/author (str author) :thesis/position (str position)
            :thesis/rationale (str rationale) :thesis/conviction (double (or conviction 0.0))
            :thesis/citations (pr-str (mapv str (or citations [])))})))

(defn- inquiry-of-proposal
  "position:<inquiryId> -> inquiryId."
  [proposal-id]
  (let [s (str proposal-id)]
    (if-let [i (str/index-of s ":")] (subs s (inc i)) s)))

(defn- parse-question
  "\"ticker=ACME;inquiry=INQ-1;...\" -> {\"ticker\" \"ACME\" ...}."
  [question]
  (into {} (keep (fn [kv] (let [[k v] (str/split kv #"=" 2)] (when (and k v) [k v]))))
        (str/split (str question) #";")))

(defn ticker-for-inquiry
  "The ticker an inquiry id is about, from any record already in the graph."
  [db inquiry-id]
  (when (blank->nil inquiry-id)
    (d/q '[:find ?name . :in $ ?i :where
           [?x :record/inquiry ?i] [?x :about/ticker ?t] [?t :entity/name ?name]]
         db (str inquiry-id))))

(defn- backfill-ticker!
  "Links the inquiry's ticker-less records (ballots, decisions) once the ticker is known."
  [conn inquiry-id ticker]
  (when (and (blank->nil inquiry-id) (blank->nil ticker))
    (let [db @conn
          orphans (d/q '[:find [?x ...] :in $ ?i :where
                         [?x :record/inquiry ?i] (not [?x :about/ticker _])] db (str inquiry-id))]
      (when (seq orphans)
        (let [{:keys [tx] links :attrs} (ticker-links db ticker nil)]
          (d/transact! conn (into tx (map #(merge {:db/id %} links)) orphans)))))))

(defn transact-proposal! [conn proposal meta]
  (let [{:keys [proposalId question options quorum]} (->m proposal)
        q (parse-question question)
        inquiry (or (get q "inquiry") (inquiry-of-proposal proposalId))
        ticker (or (get q "ticker") (tag-ticker meta) (ticker-for-inquiry @conn inquiry))
        as-of (as-of-or-seen nil meta)]
    (dated conn "proposal" inquiry ticker as-of meta
           {:proposal/id (str proposalId) :proposal/question (str question)
            :proposal/options (pr-str (mapv str (or options []))) :proposal/quorum (long (or quorum 0))})
    (backfill-ticker! conn inquiry ticker)))

(defn transact-ballot! [conn ballot meta]
  (let [{:keys [proposalId option voter]} (->m ballot)
        inquiry (inquiry-of-proposal proposalId)
        ticker (or (tag-ticker meta) (ticker-for-inquiry @conn inquiry))]
    (dated conn "ballot" inquiry ticker (as-of-or-seen nil meta) meta
           {:ballot/proposal (str proposalId) :ballot/option (str option) :ballot/voter (str voter)})))

(defn transact-decision! [conn decision meta]
  (let [{:keys [proposalId winner tally]} (->m decision)
        inquiry (inquiry-of-proposal proposalId)
        ticker (or (tag-ticker meta) (ticker-for-inquiry @conn inquiry))]
    (dated conn "decision" inquiry ticker (as-of-or-seen nil meta) meta
           {:decision/proposal (str proposalId) :decision/winner (str winner)
            :decision/tally (pr-str (into (sorted-map) (map (fn [[k v]] [(str k) (long v)])) (or tally {})))})))

(defn transact-fill! [conn fill meta]
  (let [{:keys [inquiryId ticker side quantity price filledBy logIndex asOf]} (->m fill)]
    (dated conn "fill" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:fill/side (str side) :fill/quantity (long (or quantity 0)) :fill/price (double (or price 0.0))
            :fill/filled-by (str filledBy) :fill/log-index (long (or logIndex 0))})))

(defn transact-position-book! [conn book meta]
  (let [{:keys [ticker quantity fills notional lastInquiryId lastFillBy]} (->m book)]
    (dated conn "position" (or (blank->nil lastInquiryId) (tag-inquiry meta)) ticker (as-of-or-seen nil meta) meta
           {:position/quantity (long (or quantity 0)) :position/fills (long (or fills 0))
            :position/notional (double (or notional 0.0))
            :position/last-inquiry-id (str lastInquiryId) :position/last-fill-by (str lastFillBy)})))

(defn transact-dossier! [conn dossier meta]
  (let [{:keys [inquiryId ticker markdown findingIds author asOf]} (->m dossier)]
    (dated conn "dossier" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:dossier/author (str author) :dossier/markdown (str markdown)
            :dossier/finding-ids (pr-str (mapv str (or findingIds [])))})))

(defn transact-inquiry! [conn inquiry meta]
  (let [{:keys [inquiryId ticker question maxAgeMinutes preferredModel openedBy asOf]} (->m inquiry)]
    (dated conn "inquiry" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:inquiry/id (str inquiryId) :inquiry/question (str question)
            :inquiry/max-age-minutes (long (or maxAgeMinutes 0))
            :inquiry/preferred-model (str preferredModel) :inquiry/opened-by (str openedBy)})
    (backfill-ticker! conn inquiryId ticker)))

(defn transact-evidence-expected! [conn expected meta]
  (let [{:keys [inquiryId ticker services serviceNames]} (->m expected)]
    (dated conn "evidence-expected" inquiryId ticker (as-of-or-seen nil meta) meta
           {:expected/services (long (or services 0))
            :expected/service-names (pr-str (mapv str (or serviceNames [])))})))

(defn transact-approval! [conn approval meta]
  (let [{:keys [inquiryId decisionId approvedBy asOf]} (->m approval)
        ticker (or (tag-ticker meta) (ticker-for-inquiry @conn inquiryId))]
    (dated conn "approval" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:approval/inquiry (str inquiryId) :approval/decision-id (str decisionId)
            :approval/approved-by (str approvedBy)})))

(defn transact-deck! [conn deck meta]
  (let [{:keys [inquiryId ticker markdown asOf]} (->m deck)]
    (dated conn "deck" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:deck/markdown (str markdown)})))

(defn transact-chart! [conn chart meta]
  (let [{:keys [inquiryId ticker title svg asOf]} (->m chart)]
    (dated conn "chart" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:chart/title (str title) :chart/svg (str svg)})))

(defn transact-inquiry-closed! [conn closed meta]
  (let [{:keys [inquiryId ticker outcome summary asOf]} (->m closed)]
    (dated conn "inquiry-closed" inquiryId ticker (as-of-or-seen asOf meta) meta
           {:closed/outcome (str outcome) :closed/summary (str summary)})))

(def transactors
  "Record class -> transact fn. The watch dispatches here; a new record type is a
  new schema block and a new entry in this map."
  {Finding transact-finding!
   Entity transact-entity!
   Relation transact-relation!
   ServiceDone transact-service-done!
   SentimentScore transact-sentiment-score!
   SentimentEstimate transact-sentiment-estimate!
   Thesis transact-thesis!
   VoteCapability$Proposal transact-proposal!
   VoteCapability$Ballot transact-ballot!
   VoteCapability$Decision transact-decision!
   Fill transact-fill!
   PositionBook transact-position-book!
   Dossier transact-dossier!
   Inquiry transact-inquiry!
   EvidenceExpected transact-evidence-expected!
   Approval transact-approval!
   Deck transact-deck!
   Chart transact-chart!
   InquiryClosed transact-inquiry-closed!})

(defn transact-entry!
  "Transacts one space entry: a Java record (or the map `from-entry` made of one)
  with `meta` {:entry-id :issuer :tags :seen}. Returns true when transacted, false
  when the entry id was already in the graph or the type is unknown."
  [conn record meta]
  (let [raw (core/raw record)]
    (if-let [f (get transactors (class raw))]
      (if (and (:entry-id meta) (seen? @conn (:entry-id meta)))
        false
        (do (f conn raw meta) true))
      false)))

(defn retract-entry!
  "Retracts every fact an entry contributed (lease expiry: the graph forgets what
  the space forgot). Entity nodes themselves stay; their facts and the records go."
  [conn entry-id]
  (let [id (str entry-id)
        db @conn
        eids (d/q '[:find [?e ...] :in $ ?id :where [?e :prov/entry-id ?id]] db id)
        derived (d/q '[:find [?r ...] :in $ ?id :where [?r :relation/supported-by ?id]] db id)
        tx (into (mapv (fn [e] [:db/retractEntity e]) eids)
                 (map (fn [r]
                        ;; the last supporting entry takes the derived edge with it
                        (if (= #{id} (:relation/supported-by (d/entity db r)))
                          [:db/retractEntity r]
                          [:db/retract r :relation/supported-by id])))
                 derived)]
    (when (seq tx)
      (d/transact! conn tx))
    (+ (count eids) (count derived))))
