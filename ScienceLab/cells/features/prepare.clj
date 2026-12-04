(import '(ai.badmonkey.agentspaces.api.ad AssetCard)
        '(ai.badmonkey.agentspaces.api.space Template Lease Matchers)
        '(ai.badmonkey.agentspaces.groovy.console.publication PublicationProtocol$DatasetQuery PublicationProtocol$DatasetReply)
        '(java.time Duration) '(java.util UUID)
        '(sciencelab Feature))
(def g (aspace-group "sciencelab"))
;; Discover an actual provider. Namespaces and local variables are private to each notebook.
(def source-card
  (loop [left 100]
    (let [cards (filter #(= "science-readings" (.asset %)) (.find (.discovery g) AssetCard (reify java.util.function.Predicate (test [_ card] true))))]
      (cond (= 1 (count cards)) (first cards)
            (> (count cards) 1) (throw (ex-info "Multiple raw providers: stop the extra ScienceLab suite" {}))
            (zero? left) (throw (ex-info "Run Data's Publish cell, then retry" {}))
            :else (do (Thread/sleep 100) (recur (dec left)))))))
(def reply (.request console "sciencelab" source-card
             (PublicationProtocol$DatasetQuery. (str (UUID/randomUUID)) (.asset source-card))
             PublicationProtocol$DatasetReply (Duration/ofSeconds 5)))
(when (.isEmpty reply) (throw (ex-info "Data provider did not reply; inspect Publish and retry" {})))
(def raw-rows (mapv (fn [row] (into {} (map (fn [[k v]] [(keyword k) v]) row)))
               (.readValue (com.fasterxml.jackson.databind.ObjectMapper.) (.rowsJson (.get reply)) java.util.List)))
(def source-revision (.revision (.get reply)))
(defn valid-row? [r]
  (and (= "ok" (:quality r)) (<= -20.0 (:temperature r) 60.0)
       (Double/isFinite (double (:energy r))) (pos? (:energy r))))
(def accepted (filterv valid-row? raw-rows))
(def rejected (filterv (complement valid-row?) raw-rows))
;; Chronological split: the boundary is fixed before fitting or evaluating any model.
(def features (mapv #(Feature. (int (:hour %)) (double (:temperature %)) (double (:energy %))
                     (if (< (:hour %) 80) "train" "holdout")) (sort-by :hour accepted)))
(def feature-lane (.space g "features"))
(doseq [old (.readAll feature-lane (Template/of Feature) 200)]
  (let [claim (.take feature-lane (.where (Template/of Feature) "hour" (Matchers/eq (.hour old)))
                     (Lease/of (Duration/ofSeconds 5)) (Duration/ofMillis 100))]
    (when (.isPresent claim) (.complete feature-lane (.get claim)))))
(doseq [r features] (.write feature-lane r (Lease/of (Duration/ofMinutes 20))))
{:source-rows (count raw-rows) :accepted (count accepted) :rejected (count rejected)
 :split (frequencies (map #(.split %) features)) :source-revision source-revision
 :rejected-hours (mapv :hour rejected)}
