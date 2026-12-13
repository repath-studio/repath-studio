(ns renderer.tool.impl.extension.multiline-text
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.element.handlers :as element.handlers]
   [renderer.hierarchy :as hierarchy]
   [renderer.i18n.views :as i18n.views]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]))

(hierarchy/derive! ::multiline-text ::tool.hierarchy/element)

(defmethod tool.hierarchy/help [::multiline-text :idle]
  []
  (i18n.views/t [::help "Click to start typing a multiline text."]))

(defmethod tool.hierarchy/on-activate ::multiline-text
  [db]
  (tool.handlers/set-cursor db "text"))

(defn create-el
  [db]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        [x y] (->> (tool.handlers/snapped-offset db)
                   (element.handlers/container-local-point db parent-id)
                   (mapv utils.attribute/->fixed))]
    (-> db
        (element.handlers/add
         {:type :element
          :tag :multiline-text
          :parent parent-id
          :attrs {:x x
                  :y y
                  :content ""}})
        (tool.handlers/set-state :type)
        (tool.handlers/edit))))

(defmethod tool.hierarchy/on-pointer-up [::multiline-text :idle]
  [db _e]
  (create-el db))

(defmethod tool.hierarchy/on-drag-end [::multiline-text :idle]
  [db e]
  (tool.hierarchy/on-pointer-up db e))

(rf/dispatch [::action.events/register-action
              {:id :tool/multiline-text
               :label [::label "Multiline text"]
               :icon "type"
               :event [::tool.events/activate ::multiline-text]
               :active [::tool.subs/active? ::multiline-text]}])
