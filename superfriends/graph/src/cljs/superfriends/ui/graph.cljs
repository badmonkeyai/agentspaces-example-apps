(ns superfriends.ui.graph
  "A small force layout (Fruchterman-Reingold with cooling), run to rest when the
  graph changes. Nodes are ids, edges pairs of ids; the result is {id [x y]}.")

(defn- initial [nodes width height]
  (let [n (max 1 (count nodes))
        r (* 0.4 (min width height))]
    (into {} (map-indexed (fn [i id]
                            (let [a (/ (* 2 js/Math.PI i) n)]
                              [id [(+ (/ width 2) (* r (js/Math.cos a)))
                                   (+ (/ height 2) (* r (js/Math.sin a)))]]))
                          nodes))))

(defn layout
  [nodes edges {:keys [width height iterations] :or {width 800 height 600 iterations 300}}]
  (let [nodes (vec nodes)
        n (count nodes)]
    (if (zero? n)
      {}
      (let [k (* 0.9 (js/Math.sqrt (/ (* width height) n)))
            edges (filter (fn [[a b]] (and (not= a b) (some #{a} nodes) (some #{b} nodes))) edges)]
        (loop [pos (initial nodes width height)
               t (/ (min width height) 8)
               i 0]
          (if (>= i iterations)
            pos
            (let [disp (atom (zipmap nodes (repeat [0 0])))
                  push! (fn [id dx dy] (swap! disp update id (fn [[x y]] [(+ x dx) (+ y dy)])))]
              ;; repulsion between every pair
              (doseq [a nodes b nodes :when (not= a b)]
                (let [[ax ay] (pos a) [bx by] (pos b)
                      dx (- ax bx) dy (- ay by)
                      d (max 0.01 (js/Math.sqrt (+ (* dx dx) (* dy dy))))
                      f (/ (* k k) d)]
                  (push! a (* f (/ dx d)) (* f (/ dy d)))))
              ;; attraction along edges
              (doseq [[a b] edges]
                (let [[ax ay] (pos a) [bx by] (pos b)
                      dx (- ax bx) dy (- ay by)
                      d (max 0.01 (js/Math.sqrt (+ (* dx dx) (* dy dy))))
                      f (/ (* d d) k)]
                  (push! a (- (* f (/ dx d))) (- (* f (/ dy d))))
                  (push! b (* f (/ dx d)) (* f (/ dy d)))))
              ;; gravity to the centre
              (doseq [id nodes]
                (let [[x y] (pos id)]
                  (push! id (* 0.05 (- (/ width 2) x)) (* 0.05 (- (/ height 2) y)))))
              (recur (into {} (map (fn [id]
                                     (let [[x y] (pos id) [dx dy] (@disp id)
                                           d (max 0.01 (js/Math.sqrt (+ (* dx dx) (* dy dy))))
                                           step (min d t)]
                                       [id [(-> (+ x (* step (/ dx d))) (max 30) (min (- width 30)))
                                            (-> (+ y (* step (/ dy d))) (max 20) (min (- height 20)))]]))
                                   nodes))
                     (* t 0.97)
                     (inc i)))))))))
