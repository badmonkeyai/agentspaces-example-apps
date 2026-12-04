(import '(ai.badmonkey.agentspaces.api.ad AssetCard)
        '(ai.badmonkey.agentspaces.api.space Template Lease Matchers)
        '(ai.badmonkey.agentspaces.groovy.console.publication PublicationProtocol$DatasetQuery PublicationProtocol$DatasetReply)
        '(java.time Duration) '(java.util UUID) '(sciencelab Evaluation Predict Prediction))
(def g (aspace-group "sciencelab"))
(def feature-card
  (loop [left 100]
    (let [cards (filter #(= "science-features" (.asset %)) (.find (.discovery g) AssetCard (reify java.util.function.Predicate (test [_ card] true))))]
      (cond (= 1 (count cards)) (first cards)
            (> (count cards) 1) (throw (ex-info "Multiple feature providers: stop the extra suite" {}))
            (zero? left) (throw (ex-info "Run Features' Publish cell, then retry" {}))
            :else (do (Thread/sleep 100) (recur (dec left)))))))
(def reply (.request console "sciencelab" feature-card
             (PublicationProtocol$DatasetQuery. (str (UUID/randomUUID)) (.asset feature-card))
             PublicationProtocol$DatasetReply (Duration/ofSeconds 5)))
(when (.isEmpty reply) (throw (ex-info "Feature provider did not reply; retry after checking Publish" {})))
(def rows (mapv (fn [row] (into {} (map (fn [[k v]] [(keyword k) v]) row)))
            (.readValue (com.fasterxml.jackson.databind.ObjectMapper.) (.rowsJson (.get reply)) java.util.List)))
(def training (filterv #(= "train" (:split %)) rows))
(def holdout (filterv #(= "holdout" (:split %)) rows))
(when (or (< (count training) 2) (empty? holdout)) (throw (ex-info "Need training and holdout rows" {})))
(defn mean [xs] (/ (reduce + xs) (double (count xs))))
(def mx (mean (map :temperature training)))
(def my (mean (map :energy training)))
;; Ordinary least squares is deliberately visible: no hidden trainer, model API or API key.
(def denominator (reduce + (map #(let [d (- (:temperature %) mx)] (* d d)) training)))
(when (< denominator 1.0e-12) (throw (ex-info "Temperature has no training variance" {})))
(def slope (/ (reduce + (map #(* (- (:temperature %) mx) (- (:energy %) my)) training)) denominator))
(def intercept (- my (* slope mx)))
(defn predict-energy [temperature] (+ intercept (* slope temperature)))
(def evaluation (mapv #(Evaluation. (int (:hour %)) (double (:energy %))
                        (predict-energy (:temperature %)) (- (:energy %) (predict-energy (:temperature %)))) holdout))
(defn rmse [errors] (Math/sqrt (mean (map #(* % %) errors))))
(def metrics {"trainingRows" (count training) "holdoutRows" (count holdout)
              "rmseKwh" (rmse (map #(.residual %) evaluation))
              "baselineRmseKwh" (rmse (map #(- (:energy %) my) holdout))
              "slope" slope "intercept" intercept
              "featureRevision" (.revision (.get reply))})
(def eval-lane (.space g "evaluation"))
(doseq [old (.readAll eval-lane (Template/of Evaluation) 200)]
  (let [claim (.take eval-lane (.where (Template/of Evaluation) "hour" (Matchers/eq (.hour old)))
                     (Lease/of (Duration/ofSeconds 5)) (Duration/ofMillis 100))]
    (when (.isPresent claim) (.complete eval-lane (.get claim)))))
(doseq [r evaluation] (.write eval-lane r (Lease/of (Duration/ofMinutes 20))))
metrics
