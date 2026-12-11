(ns renderer.tool.impl.extension.arc
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.action.views :as action.views]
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
   [renderer.utils.math :as utils.math]))

(hierarchy/derive! ::arc ::tool.hierarchy/element)

(rf/reg-sub
 ::active-shape?
 :<- [::document.subs/attr :arc/shape]
 (fn [shape [_ v]]
   (= (or shape (utils.attribute/initial-memo :arc :arc/shape)) v)))

(defmethod tool.hierarchy/tool-options ::arc
  []
  [action.views/button-group :arc/options])

(defn create-el
  [db]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        to-local (partial element.handlers/container-local-point db parent-id)
        attrs (-> (document.handlers/attrs db)
                  (select-keys [:stroke :fill :stroke-width]))
        [offset-x offset-y] (to-local (tool.handlers/snapped-offset db))
        [x y] (to-local (tool.handlers/snapped-position db))
        [rx ry] (->> [(abs (- x offset-x)) (abs (- y offset-y))]
                     (mapv utils.attribute/->fixed))
        shape (or (document.handlers/attr db :arc/shape)
                  (utils.attribute/initial-memo :arc :arc/shape))
        start (utils.attribute/initial-memo :arc :arc/start)
        end (utils.attribute/initial-memo :arc :arc/end)]
    (-> db
        (tool.handlers/set-state :create)
        (element.handlers/add
         {:type :element
          :tag :arc
          :parent parent-id
          :attrs (merge attrs
                        {:cx x
                         :cy y
                         :rx rx
                         :ry ry
                         :arc/start start
                         :arc/end end
                         :arc/shape shape})}))))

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
        radius (utils.math/v-sub center position)
        [rx ry] (mapv (comp utils.attribute/->fixed abs) radius)]
    (element.handlers/update-selected db #(-> %
                                              (assoc-in [:attrs :rx] rx)
                                              (assoc-in [:attrs :ry] ry)))))

(defn finalize
  [db e]
  (-> db
      (history.handlers/finalize (:timestamp e) [::create-arc "Create arc"])
      (tool.handlers/deactivate)))

(defmethod tool.hierarchy/on-drag-start [::arc :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-pointer-up [::arc :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-drag [::arc :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-down [::arc :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-pointer-move [::arc :create]
  [db e]
  (update-el db e))

(defmethod tool.hierarchy/on-drag-end [::arc :create]
  [db e]
  (finalize db e))

(defmethod tool.hierarchy/on-pointer-up [::arc :create]
  [db e]
  (finalize db e))

(rf/dispatch [::action.events/register-action
              {:id :tool/arc
               :label [::label "Arc"]
               :icon "arc"
               :event [::tool.events/activate ::arc]
               :active [::tool.subs/active? ::arc]}])

(rf/dispatch [::action.events/register-action
              {:id :arc/shape-radii
               :label [::shape-radii "Closed with two radii"]
               :icon "arc-shape-radii"
               :event [::document.events/set-attr :arc/shape "radii"]
               :active [::active-shape? "radii"]
               :enabled [::tool.subs/active? ::arc]}])

(rf/dispatch [::action.events/register-action
              {:id :arc/shape-open
               :label [::shape-open "Unclosed"]
               :icon "arc-shape-open"
               :event [::document.events/set-attr :arc/shape "open"]
               :active [::active-shape? "open"]
               :enabled [::tool.subs/active? ::arc]}])

(rf/dispatch [::action.events/register-action
              {:id :arc/shape-closed
               :label [::shape-closed "Closed"]
               :icon "arc-shape-closed"
               :event [::document.events/set-attr :arc/shape "closed"]
               :active [::active-shape? "closed"]
               :enabled [::tool.subs/active? ::arc]}])

(rf/dispatch [::action.events/register-action-group
              {:id :arc/options
               :label [::arc-options "Arc options"]
               :enabled [::tool.subs/active? ::arc]
               :actions [:arc/shape-radii
                         :arc/shape-open
                         :arc/shape-closed]}])
