(ns renderer.tool.impl.element.ellipse
  "https://www.w3.org/TR/SVG/shapes.html#EllipseElement"
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.element.handlers :as element.handlers]
   [renderer.hierarchy :as hierarchy]
   [renderer.history.handlers :as history.handlers]
   [renderer.input.handlers :as input.handlers]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]))

(hierarchy/derive! ::ellipse ::tool.hierarchy/element)

(defn create-el
  [db]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        to-local (partial element.handlers/container-local-point db parent-id)
        attrs (-> (document.handlers/attrs db)
                  (select-keys [:stroke :fill :stroke-width]))
        [offset-x offset-y] (to-local (tool.handlers/snapped-offset db))
        position (to-local (tool.handlers/snapped-position db))
        [x y] (mapv utils.attribute/->fixed position)
        [rx ry] (->> [(abs (- x offset-x)) (abs (- y offset-y))]
                     (mapv utils.attribute/->fixed))]
    (-> db
        (tool.handlers/set-state :create)
        (element.handlers/add {:type :element
                               :tag :ellipse
                               :parent parent-id
                               :attrs (merge attrs {:rx rx
                                                    :ry ry
                                                    :cx x
                                                    :cy y})}))))

(defn update-el
  [db e]
  (let [{:keys [attrs id]} (first (element.handlers/selected db))
        position (->> (tool.handlers/snapped-position db)
                      (element.handlers/local-point db id))
        {:keys [cx cy]} attrs
        center (mapv utils.length/unit->px [cx cy])
        position (cond->> position
                   (input.handlers/snap-to-angle? db e)
                   (input.handlers/snap-point-to-angle center))
        radius (utils.math/v-sub center position)
        [rx ry] (mapv (comp utils.attribute/->fixed abs) radius)]
    (element.handlers/update-selected db #(-> %
                                              (assoc-in [:attrs :rx] rx)
                                              (assoc-in [:attrs :ry] ry)))))

(defn finalize
  [db e]
  (-> db
      (history.handlers/finalize (:timestamp e)
                                 [::create-ellipse "Create ellipse"])
      (tool.handlers/deactivate)))

(defmethod tool.hierarchy/on-drag-start [::ellipse :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-pointer-up [::ellipse :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-drag [::ellipse :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-down [::ellipse :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-move [::ellipse :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-drag-end [::ellipse :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/on-pointer-up [::ellipse :create]
  [db e]
  (finalize db e))

(rf/dispatch [::action.events/register-action
              {:id :tool/ellipse
               :label [::label "Ellipse"]
               :icon "ellipse-tool"
               :event [::tool.events/activate ::ellipse]
               :active [::tool.subs/active? ::ellipse]}])
