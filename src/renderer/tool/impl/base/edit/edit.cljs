(ns renderer.tool.impl.base.edit.edit
  (:require
   [renderer.element.handlers :as element.handlers]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.history.handlers :as history.handlers]
   [renderer.i18n.views :as i18n.views]
   [renderer.input.handlers :as input.handlers]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.impl.base.edit.core :as-alias edit]
   [renderer.tool.views :as tool.views]
   [renderer.utils.extra :refer [rpartial]]
   [renderer.utils.math :as utils.math]
   [renderer.utils.transform :as utils.transform]))

(defmethod tool.hierarchy/help [::edit/edit :edit]
  []
  (i18n.views/t [::help-edit "Hold %1 to restrict direction."]
                [[tool.views/primary-mod-key]]))

(defn update-element
  [db el offset lock?]
  (let [offset (element.handlers/container-scale-offset db (:id el) offset)]
    (->> (:selected-handles el)
         (reduce (fn [db handle-id]
                   (element.handlers/update-el db (:id el)
                                               element.hierarchy/handle-drag
                                               offset handle-id lock?)) db))))

(defmethod tool.hierarchy/on-drag [::edit/edit :edit]
  [db e]
  (let [{:keys [shift-key]} e
        lock? (or (input.handlers/primary-mod? db e)
                  (input.handlers/multi-touch? db))
        {:keys [id parent]} (:clicked-element db)
        db (history.handlers/reset-state db)
        handle-selected? (element.handlers/handle-selected? db parent id)
        db (cond-> db
             (not handle-selected?)
             (element.handlers/toggle-handle-selection parent id
                                                       shift-key))
        offset (utils.math/v-add (tool.handlers/pointer-delta db)
                                 (snap.handlers/nearest-delta db))]
    (->> (element.handlers/selected db)
         (reduce (rpartial update-element offset lock?) db))))

(defmethod tool.hierarchy/on-drag-end [::edit/edit :edit]
  [db e]
  (-> db
      (tool.handlers/set-state :idle)
      (dissoc :clicked-element)
      (history.handlers/finalize (:timestamp e) [::edit/label "Edit"])))

(defmethod tool.hierarchy/snapping-points [::edit/edit :edit]
  [db]
  (when-let [{:keys [position label]
              :as el} (:clicked-element db)]
    [(with-meta
       (utils.math/v-add position (tool.handlers/pointer-delta db))
       {:label (when (= (:type el) :handle)
                 (or label [::handle "handle"]))})]))

(defmethod tool.hierarchy/snapping-elements [::edit/edit :edit]
  [db]
  (element.handlers/non-selected-visible db))

(defn self-points
  "Self-snapping points of a selected element in absolute coordinates, excluding
   dragged handle ids."
  [db el]
  (let [{:keys [id selected-handles]} el
        transform (element.handlers/transform db id)
        dragged? (fn [point]
                   (contains? selected-handles
                              (:handle-id (meta point))))]
    (into []
          (comp (remove dragged?)
                (map (fn [point]
                       (with-meta (utils.transform/point transform point)
                         (assoc (meta point) :id id)))))
          (element.hierarchy/self-snapping-points el))))

(defmethod tool.hierarchy/self-snapping-points [::edit/edit :edit]
  [db]
  (->> (element.handlers/selected db)
       (mapcat #(self-points db %))
       (into [])))
