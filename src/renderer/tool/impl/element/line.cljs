(ns renderer.tool.impl.element.line
  "https://www.w3.org/TR/SVG/shapes.html#LineElement"
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.element.handlers :as element.handlers]
   [renderer.hierarchy :as hierarchy]
   [renderer.history.handlers :as history.handlers]
   [renderer.input.handlers :as input.handlers]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.key :as utils.key]
   [renderer.utils.length :as utils.length]))

(hierarchy/derive! ::line ::tool.hierarchy/element)

(defn create-el
  [db]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        to-local (partial element.handlers/container-local-point db parent-id)
        offset (to-local (tool.handlers/snapped-offset db))
        [offset-x offset-y] (mapv utils.attribute/->fixed offset)
        origin (to-local (tool.handlers/snapped-position db))
        [x y] (mapv utils.attribute/->fixed origin)
        attrs (-> (document.handlers/attrs db)
                  (select-keys [:stroke :stroke-width]))]
    (-> db
        (tool.handlers/set-state :create)
        (element.handlers/add {:type :element
                               :tag :line
                               :parent parent-id
                               :attrs (merge attrs {:x1 offset-x
                                                    :y1 offset-y
                                                    :x2 x
                                                    :y2 y})}))))

(defn update-el
  [db e]
  (let [{:keys [attrs id]} (first (element.handlers/selected db))
        end-pos (->> (tool.handlers/snapped-position db)
                     (element.handlers/local-point db id))
        {:keys [x1 y1]} attrs
        start-pos (mapv utils.length/unit->px [x1 y1])
        end-pos (cond->> end-pos
                  (input.handlers/snap-to-angle? db e)
                  (input.handlers/snap-point-to-angle start-pos))
        [x2 y2] (mapv utils.attribute/->fixed end-pos)]
    (element.handlers/update-selected db #(-> %
                                              (assoc-in [:attrs :x2] x2)
                                              (assoc-in [:attrs :y2] y2)))))

(defn finalize
  [db e]
  (-> db
      (history.handlers/finalize (:timestamp e) [::create-line "Create line"])
      (tool.handlers/deactivate)))

(defmethod tool.hierarchy/on-drag-start [::line :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-pointer-up [::line :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-drag [::line :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-down [::line :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-move [::line :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-drag-end [::line :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/on-pointer-up [::line :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/self-snapping-points [::line :create]
  [db]
  (when-let [el (first (element.handlers/selected db))]
    (snap.handlers/element-self-points db el #{:ending-point})))

(rf/dispatch [::action.events/register-action
              {:id :tool/line
               :label [::label "Line"]
               :icon "line-tool"
               :event [::tool.events/activate ::line]
               :active [::tool.subs/active? ::line]
               :shortcuts {"All" [{:keyCode (utils.key/codes "L")}]}}])
