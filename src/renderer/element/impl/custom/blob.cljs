(ns renderer.element.impl.custom.blob
  "Custom element for https://blobs.dev/"
  (:require
   ["blobs/v2" :as blobs]
   ["svgpath" :as svgpath]
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.attribute.impl.length :as attribute.impl.length]
   [renderer.attribute.views :as attribute.views]
   [renderer.element.events :as-alias element.events]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.i18n.views :as i18n.views]
   [renderer.input.impl.pointer :as input.impl.pointer]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.svg :as utils.svg]
   [renderer.utils.transform :as utils.transform]
   [renderer.views :as views]))

(hierarchy/derive! :blob ::element.hierarchy/custom)

(hierarchy/derive! :size ::attribute.impl.length/positive-length)

(defmethod attribute.hierarchy/form-element [:blob :extraPoints]
  [_ k v attrs]
  [attribute.views/range-input k v (merge attrs {:min 0
                                                 :max 50
                                                 :step 1
                                                 :placeholder 0})])

(defmethod attribute.hierarchy/form-element [:blob :randomness]
  [_ k v attrs]
  [attribute.views/range-input k v (merge attrs {:min 0
                                                 :max 50
                                                 :step 1
                                                 :placeholder 0})])

(defmethod attribute.hierarchy/form-element [:blob :seed]
  [_ k v attrs]
  (let [random-seed (rand-int 1000000)]
    [:div.flex.flex-row.gap-px.w-full
     [attribute.views/form-input k v (merge attrs {:placeholder 0})]
     [:button.form-control-button
      {:title (i18n.views/t [::generate-random-seed "Generate random seed"])
       :disabled (:disabled attrs)
       :on-click #(rf/dispatch [::element.events/set-attr k random-seed])}
      [views/icon "refresh"]]]))

(defmethod attribute.hierarchy/description [:blob :x]
  []
  [::x "Horizontal coordinate of the blob's center."])

(defmethod attribute.hierarchy/description [:blob :y]
  []
  [::y "Vertical coordinate of the blob's center."])

(defmethod attribute.hierarchy/description [:blob :seed]
  []
  [::seed "A given seed will always produce the same blob."])

(defmethod attribute.hierarchy/description [:blob :extraPoints]
  []
  [::extra-points "The actual number of points will be `3 + extraPoints`."])

(defmethod attribute.hierarchy/description [:blob :randomness]
  []
  [::randomness "Increases the amount of variation in point position."])

(defmethod attribute.hierarchy/description [:blob :size]
  []
  [::size "The size of the bounding box."])

(defmethod attribute.hierarchy/initial [:blob :extraPoints] [] "0")

(defmethod attribute.hierarchy/initial [:blob :randomness] [] "0")

(defmethod attribute.hierarchy/initial [:blob :size] [] "0")

(defmethod element.hierarchy/properties :blob
  []
  {:icon "blob"
   :description [::description "Vector based blob."]
   :url "https://blobs.dev/"
   :ratio-locked true
   :attrs [:x
           :y
           :seed
           :extraPoints
           :randomness
           :size
           :fill
           :stroke
           :stroke-width
           :opacity
           :id
           :class]})

(defmethod element.hierarchy/render :blob
  [el]
  (let [pointer-handler (partial input.impl.pointer/handler! el)]
    [:path (merge {:d (element.hierarchy/path el)
                   :on-pointer-up pointer-handler
                   :on-pointer-down pointer-handler
                   :on-pointer-move pointer-handler}
                  (select-keys (:attrs el) [:transform
                                            :stroke
                                            :fill
                                            :stroke-width
                                            :id
                                            :class
                                            :opacity]))]))

(defmethod element.hierarchy/bbox :blob
  [el transform]
  (let [{{:keys [x y size]} :attrs} el
        [x y size] (mapv utils.length/unit->px [x y size])]
    (->> [x y (+ x size) (+ y size)]
         (utils.transform/aabb transform))))

(defmethod element.hierarchy/centroid :blob
  [el]
  (let [{{:keys [x y size]} :attrs} el
        [x y size] (mapv utils.length/unit->px [x y size])]
    (utils.math/v-add [x y] (/ size 2))))

(defmethod element.hierarchy/path :blob
  [el]
  (let [{{:keys [x y]} :attrs} el
        [x y] (mapv utils.length/unit->px [x y])
        options (->> [:seed :extraPoints :randomness :size]
                     (select-keys (:attrs el))
                     (merge (utils.attribute/defaults-with-vals :blob))
                     (reduce (fn [options [k v]] (assoc options k (int v))) {})
                     (clj->js))]
    (-> blobs
        (.svgPath options)
        (svgpath)
        (.translate x y)
        (.round 3)
        (.toString))))

(defmethod element.hierarchy/handle-drag :blob
  [el [x y] handle _lock?]
  (case handle
    :size
    (attribute.hierarchy/update-attr el :size #(+ % (min x y)))
    el))

(defmethod element.hierarchy/handles :blob
  [el]
  (let [{{:keys [x y size]} :attrs} el
        [x y size] (mapv utils.length/unit->px [x y size])]
    [{:type :handle
      :action :edit
      :label [::size-handle "size handle"]
      :parent (:id el)
      :position (utils.math/v-add [x y] size)
      :id :size}]))

(defmethod element.hierarchy/render-edit :blob
  [el]
  (let [transform @(rf/subscribe [::element.subs/transform (:id el)])
        {{:keys [x y size]} :attrs} el
        [x y size] (mapv utils.length/unit->px [x y size])
        wpoint (partial utils.transform/point transform)
        start (wpoint [x y])
        end (wpoint (utils.math/v-add [x y] size))]
    [:<>
     [utils.svg/line start end]
     [utils.svg/times start]]))

(defmethod element.hierarchy/transform :blob
  [el matrix]
  (let [[sx _ _ sy _tx _ty] matrix]
    (if-not (and (utils.transform/axis-aligned? matrix)
                 (pos? sx)
                 (= sx sy))
      (attribute.hierarchy/update-attr el :transform matrix)
      (let [{:keys [x y]} (:attrs el)
            [x y] (utils.transform/point matrix
                                         (mapv utils.length/unit->px
                                               [x y]))]
        (-> el
            (attribute.hierarchy/update-attr :x (constantly x))
            (attribute.hierarchy/update-attr :y (constantly y))
            (attribute.hierarchy/update-attr :size * sx))))))
