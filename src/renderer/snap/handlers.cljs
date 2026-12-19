(ns renderer.snap.handlers
  (:require
   [config :as config]
   [kdtree :as kdtree]
   [malli.core :as m]
   [renderer.app.db :refer [App]]
   [renderer.db :refer [Vec2]]
   [renderer.element.db :refer [Element ElementId]]
   [renderer.element.handlers :as element.handlers]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.frame.handlers :as frame.handlers]
   [renderer.ruler.handlers :as ruler.handlers]
   [renderer.snap.db :refer [AxisMatch NearestNeighbor SnapOption
                             SnapOptions]]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.utils.element :as utils.element]
   [renderer.utils.math :as utils.math]
   [renderer.utils.matrix :as utils.matrix]))

(m/=> active? [:-> App boolean?])
(defn active?
  [db]
  (boolean (and (:active-document db)
                (-> db :snap :active))))

(m/=> update-snapping [:-> App ifn? [:* any?] App])
(defn update-snapping
  [db f & more]
  (update db :snapping #(apply f (or % {}) more)))

(m/=> toggle-option [:-> App SnapOption App])
(defn toggle-option
  [db option]
  (let [is-enabled (contains? (-> db :snap :options) option)]
    (update-in db [:snap :options] (if is-enabled disj conj) option)))

(m/=> axis-participant [:-> any? [:maybe [:enum :x :y]]])
(defn axis-participant
  [point]
  (-> point meta :axis-only))

(m/=> self-points [:-> App [:sequential Vec2]])
(defn self-points
  [db]
  (if (contains? (-> db :snap :options) :nodes)
    (into [] (tool.hierarchy/self-snapping-points db))
    []))

(m/=> element-self-points [:-> App Element [:maybe [:set any?]]
                           [:sequential Vec2]])
(defn element-self-points
  "Self-snapping points of an element in absolute coordinates, excluding the
   given handle ids."
  [db {:keys [id]
       :as el} excluded-handle-ids]
  (let [transform (element.handlers/transform db id)
        excluded? (fn [point]
                    (contains? excluded-handle-ids
                               (:handle-id (meta point))))]
    (into []
          (comp (remove excluded?)
                (map (fn [point]
                       (with-meta (utils.matrix/point transform point)
                         (assoc (meta point) :id id)))))
          (element.hierarchy/self-snapping-points el))))

(m/=> nearest-neighbors [:-> App [:sequential Vec2]
                         [:sequential NearestNeighbor]])
(defn nearest-neighbors
  [db self-pts]
  (if-let [base-points (seq (remove axis-participant
                                    (tool.hierarchy/snapping-points db)))]
    (let [{:keys [viewbox-kdtree]} (:snapping db)
          self-tree (when (seq self-pts) (kdtree/build-tree self-pts))
          trees (remove nil? [viewbox-kdtree self-tree])
          nearest (fn [point]
                    (->> trees
                         (map #(kdtree/nearest-neighbor % point))
                         (remove nil?)
                         (sort-by :dist-squared)
                         (first)))]
      (into [] (keep #(some-> (nearest %) (assoc :base-point %))) base-points))
    []))

(m/=> axis-match [:->
                  [:enum :x :y] Vec2 [:* any?] number?
                  [:maybe AxisMatch]])
(defn axis-match
  [axis base-point tree threshold]
  (let [index (case axis :x 0 :y 1)
        base (nth base-point index)]
    (when-let [{:keys [point dist-squared]
                :as result}
               (kdtree/nearest-neighbor tree [base])]
      (when (< dist-squared threshold)
        {:axis axis
         :value (first point)
         :point (-> result meta :point)
         :base-point base-point
         :delta (- (first point) base)
         :dist dist-squared
         :id (-> result meta :id)
         :label (-> result meta :label)}))))

(m/=> self-axis-tree [:-> App [:enum :x :y] [:sequential Vec2] [:maybe map?]])
(defn self-axis-tree
  [db axis self-pts]
  (when (contains? (-> db :snap :options) :alignment)
    (let [index (case axis :x 0 :y 1)]
      (->> self-pts
           (mapv #(with-meta [(nth % index)] (assoc (meta %) :point %)))
           (kdtree/build-tree)))))

(m/=> nearest-axis-match [:->
                          [:enum :x :y] [:maybe [:sequential Vec2]]
                          number? [:sequential map?] [:maybe AxisMatch]])
(defn nearest-axis-match
  [axis base-points threshold trees]
  (let [participants (filter (fn [point]
                               (let [axis-only (axis-participant point)]
                                 (or (nil? axis-only) (= axis-only axis))))
                             base-points)]
    (when (seq participants)
      (->> trees
           (mapcat (fn [tree]
                     (keep #(axis-match axis % tree threshold) participants)))
           (sort-by :dist)
           (first)))))

(m/=> update-nearest-neighbors [:-> App App])
(defn update-nearest-neighbors
  [db]
  (if-not (active? db)
    db
    (let [zoom (get-in db [:documents (:active-document db) :zoom])
          threshold (Math/pow (/ config/snap-threshold zoom) 2)
          self-pts (self-points db)
          nneighbors (nearest-neighbors db self-pts)
          nneighbors (filter #(< (:dist-squared %) threshold) nneighbors)]
      (if-let [nearest (first (sort-by :dist-squared nneighbors))]
        (update-snapping db
                         #(-> %
                              (assoc :nearest-neighbors nneighbors
                                     :nearest-neighbor nearest)
                              (dissoc :nearest-x :nearest-y)))
        (let [base-points (tool.hierarchy/snapping-points db)
              trees (fn [axis]
                      (let [{:keys [x-tree y-tree]} (:snapping db)
                            external (case axis :x x-tree :y y-tree)]
                        (remove nil?
                                [external (self-axis-tree db axis self-pts)])))
              match (fn [axis]
                      (nearest-axis-match axis base-points
                                          threshold (trees axis)))]
          (update-snapping db
                           #(-> %
                                (dissoc :nearest-neighbor)
                                (assoc :nearest-neighbors nneighbors
                                       :nearest-x (match :x)
                                       :nearest-y (match :y)))))))))

(m/=> add-to-cache [:-> App SnapOptions map? Element map?])
(defn add-to-cache
  [db options cache el]
  (let [[cached-points cached-el cached-options] (get cache (:id el))]
    (if (and cached-points
             (= cached-el el)
             (= cached-options options))
      cache
      (let [points (utils.element/acc-snapping-points
                    el (element.handlers/transform db (:id el)) options)]
        (assoc cache (:id el) [points el options])))))

(m/=> update-snapping-points-cache [:->
                                    App [:maybe [:sequential Element]]
                                    App])
(defn update-snapping-points-cache
  [db els]
  (let [options (-> db :snap :options)
        ids (into #{} (map :id) els)]
    (update-snapping db
                     #(assoc % :snapping-points-cache
                             (reduce (partial add-to-cache db options)
                                     (select-keys
                                      (:snapping-points-cache %) ids)
                                     els)))))

(m/=> snapping-points [:-> App [:maybe [:sequential Element]] [:vector Vec2]])
(defn snapping-points
  [db els]
  (if (active? db)
    (let [options (-> db :snap :options)
          cache (-> db :snapping :snapping-points-cache)]
      (into []
            (mapcat (fn [el]
                      (let [[cached-points cached-el cached-options]
                            (get cache (:id el))]
                        (if (and cached-points
                                 (= cached-el el)
                                 (= cached-options options))
                          cached-points
                          (utils.element/acc-snapping-points
                           el
                           (element.handlers/transform db (:id el))
                           options))))
                    els)))
    []))

(m/=> grid-axis-values [:-> App [:enum :x :y] [:sequential [:tuple number?]]])
(defn grid-axis-values
  [db axis]
  (map (fn [value]
         (with-meta [value] {:label [::grid-line "grid line"]}))
       (ruler.handlers/axis-steps db axis)))

(m/=> element-axis-values [:-> App [:enum :x :y]
                           [:sequential [:tuple number?]]])
(defn element-axis-values
  [db axis]
  (let [index (case axis :x 0 :y 1)
        ids (vec (element.handlers/non-selected-ids db))]
    (into []
          (keep (fn [point]
                  (when (= (axis-participant point) axis)
                    (with-meta [(nth point index)]
                      {:label (-> point meta :label)}))))
          (snapping-points db (element.handlers/entities db ids)))))

(m/=> axis-values [:->
                   App [:vector Vec2] [:enum :x :y]
                   [:sequential [:tuple number?]]])
(defn axis-values
  [db points axis]
  (let [index (case axis :x 0 :y 1)
        options (-> db :snap :options)
        attrs (get-in db [:documents (:active-document db) :attrs])]
    (into (cond-> []
            (contains? options :alignment)
            (into (map (fn [point]
                         (with-meta [(nth point index)]
                           (assoc (meta point) :point point)))
                       points)))
          (cond-> []
            (and (contains? options :grid) (:grid attrs))
            (into (grid-axis-values db axis))

            (and (contains? options :guides) (:guides attrs))
            (into (element-axis-values db axis))))))

(m/=> update-viewport-tree [:-> App App])
(defn update-viewport-tree
  [db]
  (if-not (active? db)
    db
    (let [[x y width height] (frame.handlers/viewbox db)
          boundaries [[x (+ x width)] [y (+ y height)]]
          points (->> boundaries
                      (kdtree/interval-search (-> db :snapping :kdtree))
                      (remove axis-participant)
                      vec)
          axis-tree #(kdtree/build-tree (axis-values db points %))]
      (update-snapping db assoc
                       :viewbox-kdtree (kdtree/build-tree points)
                       :x-tree (axis-tree :x)
                       :y-tree (axis-tree :y)))))

(m/=> rebuild-tree [:-> App App])
(defn rebuild-tree
  [db]
  (if (active? db)
    (let [elements (tool.hierarchy/snapping-elements db)
          db (update-snapping-points-cache db elements)]
      (-> (assoc-in db [:snapping :kdtree]
                    (kdtree/build-tree (snapping-points db elements)))
          (update-viewport-tree)))
    ;; :snapping has a schema default, so it must stay present
    (assoc db :snapping {})))

(m/=> update-tree [:-> App ifn? [:vector Vec2] App])
(defn update-tree
  [db f points]
  (if (-> db :snapping :kdtree)
    (if (empty? points)
      db
      (-> (reduce #(update-snapping %1 update :kdtree f %2) db points)
          (update-viewport-tree)))
    (rebuild-tree db)))

(m/=> insert-to-tree [:-> App [:maybe [:set ElementId]] App])
(defn insert-to-tree
  [db element-ids]
  (let [elements (element.handlers/entities db (vec element-ids))
        points (snapping-points db elements)]
    (update-tree db kdtree/insert points)))

(m/=> delete-from-tree [:-> App [:maybe [:set ElementId]] App])
(defn delete-from-tree
  [db element-ids]
  (let [elements (element.handlers/entities db (vec element-ids))
        points (snapping-points db elements)
        deleted-ids (filter #(nil? (element.handlers/entity db %))
                            element-ids)]
    (cond-> (update-tree db kdtree/delete points)
      (and (seq deleted-ids)
           (:snapping-points-cache (:snapping db)))
      (update-snapping update :snapping-points-cache
                       #(apply dissoc % deleted-ids)))))

(m/=> nearest-delta [:-> App Vec2])
(defn nearest-delta
  [db]
  (let [{:keys [nearest-neighbor nearest-x nearest-y]} (:snapping db)]
    (if-let [{:keys [point base-point]} nearest-neighbor]
      (utils.math/v-sub point base-point)
      (let [dx (or (:delta nearest-x) 0)
            dy (or (:delta nearest-y) 0)]
        [dx dy]))))

(m/=> snap-with [:-> App ifn? [:* any?] App])
(defn snap-with
  [db f & more]
  (if (active? db)
    (let [db (update-nearest-neighbors db)
          {:keys [nearest-neighbor nearest-x nearest-y]} (:snapping db)]
      (if (or nearest-neighbor nearest-x nearest-y)
        (apply f db (nearest-delta db) more)
        db))
    db))
