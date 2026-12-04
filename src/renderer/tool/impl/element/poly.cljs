(ns renderer.tool.impl.element.poly
  "An abstraction for polygons and polylines that have similar behavior."
  (:require
   [clojure.string :as string]
   [renderer.element.handlers :as element.handlers]
   [renderer.element.impl.shape.poly :as element.impl.shape.poly]
   [renderer.hierarchy :as hierarchy]
   [renderer.i18n.views :as i18n.views]
   [renderer.input.handlers :as input.handlers]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.views :as tool.views]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]))

(hierarchy/derive! ::tool.hierarchy/poly ::tool.hierarchy/element)

(defmethod tool.hierarchy/help [::tool.hierarchy/poly :idle]
  []
  (i18n.views/t [::click-to-start "Click to start drawing."]))

(defmethod tool.hierarchy/help [::tool.hierarchy/poly :create]
  []
  (i18n.views/t [::help-create
                 [:div "Click to add more points.
                        Hold %1 to snap to 15° increments.
                        Right click or double click to finalize the shape."]]
                [[tool.views/primary-mod-key]]))

(defn update-points
  [db f]
  (element.handlers/update-selected db update-in [:attrs :points] f))

(defn drop-last-point
  [db]
  (update-points db #(->> (utils.attribute/points->vec %)
                          (drop-last)
                          (flatten)
                          (string/join " "))))

(defn local-pointer-position
  [db e]
  (cond->> (tool.handlers/snapped-position db)
    :always
    (element.handlers/local-point db)

    (input.handlers/snap-to-angle? db e)
    (input.handlers/snap-point-to-angle (->> (element.handlers/selected db)
                                             first :attrs :points
                                             (utils.attribute/points->vec)
                                             pop peek
                                             (mapv utils.length/unit->px)))

    :always
    (mapv utils.attribute/->fixed)))

(defmethod tool.hierarchy/on-pointer-up [::tool.hierarchy/poly :create]
  [db e]
  (-> db
      (tool.handlers/push-state)
      (update-points #(->> (local-pointer-position db e)
                           (into [%])
                           (string/join " ")))))

(defmethod tool.hierarchy/on-drag-end [::tool.hierarchy/poly :create]
  [db e]
  (tool.hierarchy/on-pointer-up db e))

(defmethod tool.hierarchy/on-context-menu [::tool.hierarchy/poly :create]
  [db e]
  (tool.hierarchy/on-double-click db e))

(defmethod tool.hierarchy/on-pointer-move [::tool.hierarchy/poly :create]
  [db e]
  (let [point (local-pointer-position db e)]
    (cond-> db
      (= (:state db) :create)
      (update-points #(let [point-vector (utils.attribute/points->vec %)
                            point-vector (cond-> point-vector
                                           (second point-vector)
                                           (drop-last))]
                        (->> (concat point-vector point)
                             (flatten)
                             (string/join " ")))))))

(defmethod tool.hierarchy/on-drag-start [::tool.hierarchy/poly :idle]
  [db e]
  (tool.hierarchy/on-pointer-up db e))

(defmethod tool.hierarchy/on-drag [::tool.hierarchy/poly :create]
  [db e]
  (tool.hierarchy/on-pointer-move db e))

(defmethod tool.hierarchy/self-snapping-points [::tool.hierarchy/poly :create]
  [db]
  (when-let [{:keys [attrs]
              :as el} (first (element.handlers/selected db))]
    (let [points (utils.attribute/points->vec (:points attrs))
          moving-id (element.impl.shape.poly/point-id
                     (dec (count points)))]
      (snap.handlers/element-self-points db el #{moving-id}))))
