(ns renderer.tool.impl.base.transform.core
  (:require
   [malli.core :as m]
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.action.views :as action.views]
   [renderer.app.subs :as-alias app.subs]
   [renderer.document.events :as-alias document.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.document.subs :as-alias document.subs]
   [renderer.element.db :refer [Element]]
   [renderer.element.handlers :as element.handlers]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.impl.base.transform.clone]
   [renderer.tool.impl.base.transform.edit]
   [renderer.tool.impl.base.transform.idle]
   [renderer.tool.impl.base.transform.rotate :as transform.rotate]
   [renderer.tool.impl.base.transform.scale :as transform.scale]
   [renderer.tool.impl.base.transform.select :as transform.select]
   [renderer.tool.impl.base.transform.translate]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.tool.views :as tool.views]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.bounds :as utils.bounds]
   [renderer.utils.svg :as utils.svg]))

(hierarchy/derive! ::transform ::tool.hierarchy/tool)

(hierarchy/derive! :translate ::drag)
(hierarchy/derive! :select ::drag)
(hierarchy/derive! :clone ::drag)

(defmethod tool.hierarchy/snapping-points [::transform ::selection-drag]
  [db]
  (let [selected (element.handlers/selected db)]
    (if (next selected)
      (utils.bounds/->snapping-points (element.handlers/bbox db)
                                      (-> db :snap :options))
      (snap.handlers/snapping-points db (filter :visible selected)))))

(rf/dispatch [::action.events/register-action
              {:id :transform/toggle-aspect-ratio-lock
               :label [::lock-aspect-ratio "Lock aspect ratio"]
               :icon "aspect-ratio"
               :event [::document.events/toggle-attr
                       ::transform.scale/ratio-locked]
               :active [::document.subs/attr ::transform.scale/ratio-locked]
               :enabled [::tool.subs/active? ::transform]}])

(rf/dispatch [::action.events/register-action
              {:id :transform/toggle-scale-children
               :label [::scale-children "Scale children"]
               :icon "scale-children"
               :event [::document.events/toggle-attr
                       ::transform.scale/recursive]
               :active [::document.subs/attr ::transform.scale/recursive]
               :enabled [::tool.subs/active? ::transform]}])

(rf/dispatch [::action.events/register-action
              {:id :transform/toggle-scale-in-place
               :label [::scale-in-place "Scale in place"]
               :icon "in-place"
               :event [::document.events/toggle-attr ::transform.scale/in-place]
               :active [::document.subs/attr ::transform.scale/in-place]
               :enabled [::tool.subs/active? ::transform]}])

(rf/dispatch [::action.events/register-action
              {:id :transform/toggle-select-intersecting
               :label [::select-intersecting "Select intersecting elements"]
               :icon "intersect"
               :event [::document.events/toggle-attr
                       ::transform.select/intersecting]
               :active [::document.subs/attr ::transform.select/intersecting]
               :enabled [::tool.subs/active? ::transform]}])

(rf/dispatch [::action.events/register-action-group
              {:id :transform/options
               :label [::transform-options "Transform options"]
               :enabled [::tool.subs/active? ::transform]
               :actions [:transform/toggle-aspect-ratio-lock
                         :transform/toggle-scale-children
                         :transform/toggle-scale-in-place
                         :transform/toggle-select-intersecting]}])

(defmethod tool.hierarchy/tool-options ::transform
  []
  [action.views/button-group :transform/options])

(defmethod tool.hierarchy/on-deactivate ::transform
  [db]
  (-> db
      (document.handlers/clear-ignored)
      (document.handlers/clear-hovered)
      (assoc :pivot-point [0 0])
      (assoc :anchor-offset (:anchor-point db))
      (tool.handlers/set-select-box nil)))

(defn pivot-handle
  []
  (let [pivot-point @(rf/subscribe [::tool.subs/pivot-point])
        bbox @(rf/subscribe [::element.subs/bbox])
        anchor-offset @(rf/subscribe [::tool.subs/anchor-offset])
        state @(rf/subscribe [::tool.subs/state])
        handle-size @(rf/subscribe [::document.subs/handle-size])
        position (when bbox
                   (let [[min-x min-y] bbox
                         [w h] (utils.bounds/->dimensions bbox)
                         [fx fy] anchor-offset]
                     [(+ min-x (* fx w)) (+ min-y (* fy h))]))]
    [:g
     (when (and pivot-point (contains? #{:scale :rotate} state))
       [utils.svg/times pivot-point])
     (when (and bbox (contains? #{:edit :idle} state))
       [:g
        [utils.svg/cross position (* handle-size 1.5)]
        [tool.views/handle {:id :pivot-handle
                            :position position
                            :rounded true
                            :type :handle
                            :label [::pivot-point "pivot point"]
                            :action :edit}]])]))

(m/=> bounding-box [:-> Element boolean? any?])
(defn bounding-box
  [el dashed?]
  (some-> (:bbox el)
          (utils.svg/bounding-box dashed?)))

(defn area-label
  [bbox]
  (let [area @(rf/subscribe [::element.subs/area])
        zoom @(rf/subscribe [::document.subs/zoom])
        handle-size @(rf/subscribe [::document.subs/handle-size])]
    (when (pos? area)
      (let [[min-x min-y max-x] bbox
            x (+ min-x (/ (- max-x min-x) 2))
            y (- min-y (/ handle-size 2) (/ 15 zoom))
            text (str (utils.attribute/->fixed area 2 false) " px²")]
        [utils.svg/label text {:x x
                               :y y}]))))

(defn size-label
  [bbox]
  (let [zoom @(rf/subscribe [::document.subs/zoom])
        handle-size @(rf/subscribe [::document.subs/handle-size])
        [min-x _min-y max-x y2] bbox
        x (+ min-x (/ (- max-x min-x) 2))
        y (+ y2 (/ handle-size 2) (/ 15 zoom))
        [w h] (utils.bounds/->dimensions bbox)
        text (str (utils.attribute/->fixed w 2 false)
                  " x "
                  (utils.attribute/->fixed h 2 false))]
    [utils.svg/label text {:x x
                           :y y}]))

(defn scale-overlays
  [state bbox]
  (when (and (= state :scale) (seq bbox))
    [:<>
     [area-label bbox]
     [size-label bbox]]))

(m/=> bounding-boxes [:-> [:sequential Element] boolean? any?])
(defn bounding-boxes
  [elements dashed?]
  (into [:<>] (map #(bounding-box % dashed?) elements)))

(defn bbox-overlays
  [state bbox idle? transformable?]
  (when (seq bbox)
    [:<>
     [utils.svg/bounding-box bbox false]
     (when (and (contains? #{:idle :rotate} state) transformable?)
       [transform.rotate/handle])
     (when (and idle? transformable?)
       [tool.views/corner-handles bbox])]))

(defmethod tool.hierarchy/render ::transform
  []
  (let [state @(rf/subscribe [::tool.subs/state])
        selected-elements @(rf/subscribe [::element.subs/selected])
        bbox @(rf/subscribe [::element.subs/bbox])
        hovered-elements @(rf/subscribe [::element.subs/hovered])
        idle? @(rf/subscribe [::tool.subs/idle?])
        transformable? @(rf/subscribe [::element.subs/transformable?])
        touch? @(rf/subscribe [::app.subs/supported-feature? :touch])
        select-box @(rf/subscribe [::tool.subs/select-box])]
    [:<>
     (when idle?
       (bounding-boxes selected-elements false))

     (when (or (not touch?) (= state :select))
       (bounding-boxes hovered-elements true))

     (bbox-overlays state bbox idle? transformable?)

     (scale-overlays state bbox)

     (when transformable?
       [pivot-handle])

     [element.hierarchy/render select-box]]))

(rf/dispatch [::action.events/register-action
              {:id :tool/transform
               :label [::label "Transform"]
               :icon "pointer"
               :event [::tool.events/activate ::transform]
               :active [::tool.subs/active? ::transform]}])

(rf/reg-global-interceptor
 (rf/->interceptor
  :id ::clear-anchor
  :after (fn [context]
           (let [db (rf/get-effect context :db)]
             (if (:active-document db)
               (let [selected-ids (element.handlers/selected-ids db)
                     prev-selected-ids
                     (let [db (rf/get-coeffect context :db)]
                       (when (:active-document db)
                         (element.handlers/selected-ids db)))]
                 (cond-> context
                   (not= selected-ids prev-selected-ids)
                   (rf/assoc-effect :db (assoc db
                                               :anchor-point [0.5 0.5]
                                               :anchor-offset [0.5 0.5]))))
               context)))))
