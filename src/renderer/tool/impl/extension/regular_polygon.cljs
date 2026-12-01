(ns renderer.tool.impl.extension.regular-polygon
  "Creates :regular-polygon elements by dragging from the center outwards,
   like the circle tool."
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.document.events :as-alias document.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.document.subs :as-alias document.subs]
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
   [renderer.utils.math :as utils.math]
   [renderer.views :as views]))

(hierarchy/derive! ::regular-polygon ::tool.hierarchy/element)

(defmethod tool.hierarchy/tool-options ::regular-polygon
  []
  (let [sides (or @(rf/subscribe [::document.subs/attr :regular-polygon/sides])
                  3)]
    [:div.flex.items-center.gap-2.p-1
     [:span.w-3.text-right sides]
     [views/slider
      {:min 3
       :max 12
       :step 1
       :class "w-32"
       :value [sides]
       :on-value-change (fn [[v]] (rf/dispatch [::document.events/set-attr
                                                :regular-polygon/sides v]))}]]))

(defn create-el
  [db]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        sides (document.handlers/attr db :regular-polygon/sides)
        to-local (partial element.handlers/container-local-point db parent-id)
        offset (to-local (tool.handlers/snapped-offset db))
        position (to-local (tool.handlers/snapped-position db))
        radius (utils.math/distance position offset)
        [cx cy] offset
        attrs (-> (document.handlers/attrs db)
                  (select-keys [:stroke :fill :stroke-width]))]
    (-> db
        (tool.handlers/set-state :create)
        (element.handlers/add {:type :element
                               :tag :regular-polygon
                               :parent parent-id
                               :attrs (merge attrs {:cx cx
                                                    :cy cy
                                                    :r radius
                                                    :sides (or sides 3)
                                                    :rotation "0"})}))))

(defn update-el
  [db e]
  (let [{:keys [id attrs]} (first (element.handlers/selected db))
        position (->> (tool.handlers/snapped-position db)
                      (element.handlers/local-point db id))
        {:keys [cx cy]} attrs
        center (mapv utils.length/unit->px [cx cy])
        position (cond->> position
                   (input.handlers/snap-to-angle? db e)
                   (input.handlers/snap-point-to-angle center))
        radius (-> position
                   (utils.math/distance center)
                   (utils.attribute/->fixed))
        rotation (-> (+ 90 (utils.math/angle center position))
                     (mod 360)
                     (utils.attribute/->fixed))]
    (element.handlers/update-selected
     db #(-> %
             (assoc-in [:attrs :r] radius)
             (assoc-in [:attrs :rotation] rotation)))))

(defn finalize
  [db e]
  (-> db
      (history.handlers/finalize (:timestamp e) [::create-regular-polygon
                                                 "Create regular polygon"])
      (tool.handlers/deactivate)))

(defmethod tool.hierarchy/on-drag-start [::regular-polygon :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-pointer-up [::regular-polygon :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-drag [::regular-polygon :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-down [::regular-polygon :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-move [::regular-polygon :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-drag-end [::regular-polygon :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/on-pointer-up [::regular-polygon :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/snapping-points [::regular-polygon :create]
  [db]
  [(with-meta
     (:local-pointer-pos db)
     {:label [::polygon-radius "polygon radius"]})])

(rf/dispatch [::action.events/register-action
              {:id :tool/regular-polygon
               :label [::label "Regular polygon"]
               :icon "triangle"
               :event [::tool.events/activate ::regular-polygon]
               :active [::tool.subs/active? ::regular-polygon]}])
