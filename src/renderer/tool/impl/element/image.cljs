(ns renderer.tool.impl.element.image
  "https://www.w3.org/TR/SVG/embedded.html#ImageElement"
  (:require
   [config :as config]
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.app.events :as-alias app.events]
   [renderer.app.handlers :as app.handlers]
   [renderer.effects :as-alias effects]
   [renderer.element.effects :as-alias element.effects]
   [renderer.element.events :as-alias element.events]
   [renderer.element.handlers :as element.handlers]
   [renderer.hierarchy :as hierarchy]
   [renderer.i18n.views :as i18n.views]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.key :as utils.key]))

(hierarchy/derive! ::image ::tool.hierarchy/element)

(defmethod tool.hierarchy/tool-options ::image [])

(defmethod tool.hierarchy/help [::image :idle]
  []
  (i18n.views/t [::click-to-place "Click to place an image."]))

(defmethod tool.hierarchy/on-drag-end [::image :idle]
  [db e]
  (tool.hierarchy/on-pointer-up db e))

(defmethod tool.hierarchy/on-pointer-up [::image :idle]
  [db _e]
  (app.handlers/enqueue-fx
   db
   [::effects/file-open
    {:options {:startIn "pictures"
               :id "image-picker"
               :types [{:accept config/image-mime-types}]}
     :on-success [::success]
     :on-error [::app.events/toast-error]}]))

(rf/reg-event-fx
 ::success
 (fn [{:keys [db]} [_ _file-handle file]]
   (let [parent-id (:id (element.handlers/hovered-svg db))
         to-local (partial element.handlers/container-local-point db parent-id)
         position (to-local (tool.handlers/snapped-position db))]
     {:db (tool.handlers/deactivate db)
      ::element.effects/import-image
      {:file file
       :on-success [::element.events/add]
       :on-error [::app.events/toast-error]
       :parent parent-id
       :position position}})))

(rf/dispatch [::action.events/register-action
              {:id :tool/image
               :label [::label "Image"]
               :icon "image"
               :event [::tool.events/activate ::image]
               :active [::tool.subs/active? ::image]
               :shortcuts {"All" [{:keyCode (utils.key/codes "I")}]}}])
