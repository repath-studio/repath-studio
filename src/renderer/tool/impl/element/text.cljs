(ns renderer.tool.impl.element.text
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
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.key :as utils.key]))

(hierarchy/derive! ::text ::tool.hierarchy/element)

(defmethod tool.hierarchy/tool-options ::text [])

(defmethod tool.hierarchy/help [::text :idle]
  []
  (i18n.views/t [::help "Click to start typing."]))

(defmethod tool.hierarchy/on-activate ::text
  [db]
  (tool.handlers/set-cursor db "text"))

(defmethod tool.hierarchy/on-pointer-up [::text :idle]
  [db _e]
  (let [parent-id (:id (element.handlers/hovered-svg db))
        [offset-x offset-y] (->> (tool.handlers/snapped-offset db)
                                 (element.handlers/container-local-point
                                  db parent-id)
                                 (mapv utils.attribute/->fixed))
        el {:type :element
            :tag :text
            :parent parent-id
            :content [{:tag :text-node
                       :attrs {:content ""}}]
            :attrs {:x offset-x
                    :y offset-y}}
        db (element.handlers/add db el)
        node-id (first (:children (first (element.handlers/selected db))))]
    (-> db
        (element.handlers/deselect)
        (element.handlers/select node-id)
        (tool.handlers/set-state :type)
        (tool.handlers/edit))))

(defmethod tool.hierarchy/on-drag-end [::text :idle]
  [db e]
  (tool.hierarchy/on-pointer-up db e))

(rf/dispatch [::action.events/register-action
              {:id :tool/text
               :label [::label "Text"]
               :icon "text"
               :event [::tool.events/activate ::text]
               :active [::tool.subs/active? ::text]
               :shortcuts {"All" [{:keyCode (utils.key/codes "T")}]}}])
