;; Capture coefficients, rather than consulting mutable namespace globals on each request.
(let [a intercept b slope frozen-metrics metrics]
  (.publishModel console
    {:name "science-energy-ols" :version "synthetic-v1" :group "sciencelab" :space "requests"
     :requestType Predict :responseType Prediction :tasks ["regress"] :modality "tabular"
     :engine "clojure-ols" :licence "Apache-2.0" :features "temperature"
     :upstream "Seeded synthetic energy observations; chronological holdout, not a production forecast"
     :metrics frozen-metrics
     :predict (fn [request]
                (let [x (.temperature request)]
                  (if (and (Double/isFinite x) (<= -20.0 x 60.0))
                    (Prediction. (.requestId request) "science-energy-ols" (+ a (* b x)) "ok")
                    (Prediction. (.requestId request) "science-energy-ols" 0.0 "outside-domain"))))}))
