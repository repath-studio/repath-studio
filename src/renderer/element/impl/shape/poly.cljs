(ns renderer.element.impl.shape.poly
  "An abstraction for polygons and polylines that have similar behavior."
  (:require
   [clojure.string :as string]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.handlers :as input.handlers]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.element :as utils.element]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.transform :as utils.transform]
   [renderer.utils.vec :as utils.vec]))

(hierarchy/derive! ::element.hierarchy/poly ::element.hierarchy/shape)

(defn point-id
  [index]
  (keyword (str index)))

(def partition-to-px
  (comp (map utils.length/unit->px)
        (partition-all 2)))

(defn points->px
  [points]
  (into [] partition-to-px (utils.attribute/str->seq points)))

(defn translate
  [[offset-x offset-y] points [point-x point-y]]
  (conj points
        (some-> point-x (utils.length/transform + offset-x))
        (some-> point-y (utils.length/transform + offset-y))))

(defmethod element.hierarchy/translate ::element.hierarchy/poly
  [el offset]
  (update-in el
             [:attrs :points]
             #(->> (utils.attribute/str->seq %)
                   (transduce (partition-all 2)
                              (completing (partial translate offset))
                              [])
                   (string/join " ")
                   (string/trim))))

(defmethod element.hierarchy/scale ::element.hierarchy/poly
  [el ratio pivot-point]
  (let [bounds-min (into [] (take 2 (utils.element/local-bbox el)))
        offset (utils.element/scale-offset ratio pivot-point)]
    (update-in el
               [:attrs :points]
               #(->> (utils.attribute/str->seq %)
                     (transduce
                      partition-to-px
                      (completing
                       (fn [points point]
                         (let [rel-point (utils.math/v-sub bounds-min point)
                               offset (->> ratio
                                           (utils.math/v-mul rel-point)
                                           (utils.math/v-sub rel-point)
                                           (utils.math/v-add offset))]
                           (translate offset points point))))
                      [])
                     (string/join " ")
                     (string/trim)))))

(defmethod element.hierarchy/rotate ::element.hierarchy/poly
  [el angle pivot-point]
  (update-in el
             [:attrs :points]
             #(->> (into [] partition-to-px (utils.attribute/str->seq %))
                   (mapcat (fn [point]
                             (->> (utils.transform/rotate-point
                                   point angle pivot-point)
                                  (mapv utils.attribute/->fixed))))
                   (string/join " "))))

(defn handle
  [el index point]
  (let [position (mapv utils.length/unit->px point)]
    {:id (point-id index)
     :position position
     :label [::point "point"]
     :type :handle
     :action :edit
     :parent (:id el)}))

(defmethod element.hierarchy/handles ::element.hierarchy/poly
  [el]
  (->> (utils.attribute/points->vec (-> el :attrs :points))
       (map-indexed (partial handle el))
       (into [])))

(defmethod element.hierarchy/handle-drag ::element.hierarchy/poly
  [el offset handle-id lock?]
  (let [index (js/parseInt (name handle-id))
        [x y] (cond-> offset lock? input.handlers/lock-direction)
        transform-point (fn [[px py]]
                          (list (utils.length/transform px + x)
                                (utils.length/transform py + y)))]
    (update-in el [:attrs :points] #(-> (utils.attribute/points->vec %)
                                        (update index transform-point)
                                        (flatten)
                                        (->> (string/join " "))))))

(defmethod element.hierarchy/bbox ::element.hierarchy/poly
  [el transform]
  (let [points (-> el :attrs :points utils.attribute/points->vec)
        pts (mapv (fn [[x y]]
                    (utils.transform/point transform
                                           [(utils.length/unit->px x)
                                            (utils.length/unit->px y)]))
                  points)
        xs (map first pts)
        ys (map second pts)]
    [(apply min xs) (apply min ys) (apply max xs) (apply max ys)]))

(defn ->vertices
  [el]
  (-> el :attrs :points points->px))

(defmethod element.hierarchy/area ::element.hierarchy/poly
  [el]
  (let [vertices (->vertices el)
        count-v (count vertices)]
    (/ (reduce-kv (fn [area index point]
                    (let [point-b (if (= index (dec count-v))
                                    (first vertices)
                                    (nth vertices (inc index)))]
                      (+ area
                         (- (* (first point) (second point-b))
                            (* (first point-b) (second point))))))
                  0
                  vertices) 2)))

(defmethod element.hierarchy/centroid ::element.hierarchy/poly
  [el]
  ;; Calculates the centroid of a polygon using an extension of the Shoelace
  ;; Formula. This method works for both convex and concave polygons, but not
  ;; for self-intersecting ones.
  (let [vertices (->vertices el)
        count-v (count vertices)
        [cx cy cross-sum] (reduce-kv
                           (fn [[cx cy s] index [x1 y1]]
                             (let [[x2 y2] (if (= index (dec count-v))
                                             (first vertices)
                                             (nth vertices (inc index)))
                                   cross (- (* x1 y2) (* x2 y1))]
                               [(+ cx (* (+ x1 x2) cross))
                                (+ cy (* (+ y1 y2) cross))
                                (+ s cross)]))
                           [0 0 0]
                           vertices)
        denom (* 3 cross-sum)]
    [(/ cx denom) (/ cy denom)]))

(defmethod element.hierarchy/snapping-points ::element.hierarchy/poly
  [el]
  (mapv #(with-meta % {:label [::point "point"]}) (->vertices el)))

(defmethod element.hierarchy/delete-segments ::element.hierarchy/poly
  [el]
  (let [points (-> el :attrs :points utils.attribute/points->vec)
        segments (->> (:selected-handles el)
                      (map #(js/parseInt (name %)))
                      (into #{}))
        updated-points (->> points
                            (keep-indexed (fn [index point]
                                            (when-not (contains? segments index)
                                              point)))
                            (flatten)
                            (string/join " "))]
    (-> el
        (assoc :selected-handles #{})
        (assoc-in [:attrs :points] updated-points))))

(defn edge-endpoints
  [el vertices]
  (let [n (count vertices)
        closed? (= :polygon (:tag el))
        end-idx (if closed?
                  (fn [i] (mod (inc i) n))
                  (fn [i] (inc i)))]
    (map (fn [i] [i (vertices i) (vertices (end-idx i))])
         (range (if closed? n (dec n))))))

(defn closest-point-on-segment
  [point start end]
  (let [direction (utils.math/v-sub end start)
        squared-length (utils.math/v-dot direction direction)
        fraction (if (zero? squared-length)
                   0
                   (-> (utils.math/v-sub point start)
                       (utils.math/v-dot direction)
                       (/ squared-length)
                       (utils.math/clamp 0 1)))
        projection (utils.math/v-add start
                                     (utils.math/v-mul direction fraction))]
    {:position projection
     :distance (utils.math/distance point projection)}))

(defn closest-edge
  [el pos]
  (reduce (fn [best [i start end]]
            (let [edge (assoc (closest-point-on-segment pos start end)
                              :index i
                              :start start
                              :end end)]
              (if (and best (< (:distance best) (:distance edge)))
                best
                edge)))
          nil
          (edge-endpoints el (->vertices el))))

(defmethod element.hierarchy/closest-point ::element.hierarchy/poly
  [el transform position]
  (let [pos (utils.element/untransform-point transform position)
        closest (some-> (closest-edge el pos) :position)]
    (when closest
      (utils.transform/point transform closest))))

(defmethod element.hierarchy/insert-point ::element.hierarchy/poly
  [el transform position]
  (let [pos (utils.element/untransform-point transform position)
        edge (closest-edge el pos)
        point (:position edge)
        inserted? (and point
                       (every? #(> (utils.math/distance point %) 1e-3)
                               [(:start edge) (:end edge)]))
        index (inc (:index edge))
        points (utils.attribute/points->vec (get-in el [:attrs :points]))
        new-points (->> (mapv utils.attribute/->fixed point)
                        (utils.vec/add points index)
                        (flatten)
                        (string/join " "))]
    (if inserted?
      [(assoc-in el [:attrs :points] new-points)
       (point-id index)]
      [el nil])))

(defmethod element.hierarchy/self-snapping-points ::element.hierarchy/poly
  [el]
  (map-indexed (fn [index point]
                 (with-meta point
                   (assoc (meta point) :handle-id (point-id index))))
               (element.hierarchy/snapping-points el)))
