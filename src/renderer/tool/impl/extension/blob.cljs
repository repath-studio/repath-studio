(ns renderer.tool.impl.extension.blob
  "Custom element for https://blobs.dev/"
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.element.handlers :as element.handlers]
   [renderer.hierarchy :as hierarchy]
   [renderer.history.handlers :as history.handlers]
   [renderer.i18n.views :as i18n.views]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.math :as utils.math]))

(hierarchy/derive! ::blob ::tool.hierarchy/element)

(defmethod tool.hierarchy/help [::blob :idle]
  []
  (i18n.views/t [::click-and-drag "Click and drag to create an element."]))

(defmethod tool.hierarchy/help [::blob :create]
  []
  (i18n.views/t [::release-to-finalize "Release to finalize the element."]))

(defn attributes
  [db]
  (let [{:keys [id]} (first (element.handlers/selected db))
        position (->> (tool.handlers/snapped-position db)
                      (element.handlers/local-point db id))
        offset (->> (tool.handlers/snapped-offset db)
                    (element.handlers/local-point db id))
        radius (utils.math/distance offset position)
        [offset-x offset-y] offset
        attrs (-> (document.handlers/attrs db)
                  (select-keys [:stroke :fill :stroke-width]))]
    (merge attrs {:x (utils.attribute/->fixed (- offset-x radius))
                  :y (utils.attribute/->fixed (- offset-y radius))
                  :size (utils.attribute/->fixed (* radius 2))})))

(defmethod tool.hierarchy/on-drag-start [::blob :idle]
  [db _e]
  (let [seed (rand-int 1000000)]
    (-> (tool.handlers/set-state db :create)
        (element.handlers/add {:type :element
                               :tag :blob
                               :attrs (merge (attributes db)
                                             {:seed seed
                                              :extraPoints 8
                                              :randomness 4})}))))

(defmethod tool.hierarchy/on-drag [::blob :create]
  [db _e]
  (let [attrs (attributes db)
        assoc-attr (fn [el [k v]] (assoc-in el [:attrs k] (str v)))]
    (element.handlers/update-selected db #(reduce assoc-attr % attrs))))

(defmethod tool.hierarchy/on-drag-end [::blob :create]
  [db e]
  (-> db
      (history.handlers/finalize (:timestamp e) [::create-blob "Create blob"])
      (tool.handlers/deactivate)))

(rf/dispatch [::action.events/register-action
              {:id :tool/blob
               :label [::label "Blob"]
               :icon "blob"
               :event [::tool.events/activate ::blob]
               :active [::tool.subs/active? ::blob]}])
