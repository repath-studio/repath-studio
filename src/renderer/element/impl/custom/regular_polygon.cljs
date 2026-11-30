(ns renderer.element.impl.custom.regular-polygon
  "A regular polygon with a configurable number of sides, rendered as an SVG
   <polygon>."
  (:require
   [clojure.string :as string]
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.attribute.impl.angle :as-alias attribute.impl.angle]
   [renderer.attribute.views :as attribute.views]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.handlers :as input.handlers]
   [renderer.input.impl.pointer :as input.impl.pointer]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.element :as utils.element]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.svg :as utils.svg]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! :regular-polygon ::element.hierarchy/custom)
(hierarchy/derive! :rotation ::attribute.impl.angle/angle)

(defn rotation
  [el]
  (or (-> el :attrs :rotation utils.transform/->number) 0))

(defn vertices
  [el]
  (let [{{:keys [cx cy r sides]} :attrs} el
        [cx cy r] (mapv utils.length/unit->px [cx cy r])
        n (int sides)
        start (+ (- (/ Math/PI 2))
                 (* (rotation el) (/ Math/PI 180)))
        step (/ (* 2 Math/PI) n)]
    (mapv (fn [k]
            (let [a (+ start (* k step))]
              [(+ cx (* r (Math/cos a)))
               (+ cy (* r (Math/sin a)))]))
          (range n))))

(defn points
  [el]
  (->> (vertices el)
       (map (fn [[x y]]
              (str (utils.attribute/->fixed x)
                   ","
                   (utils.attribute/->fixed y))))
       (string/join " ")))

(defmethod attribute.hierarchy/form-element [:regular-polygon :sides]
  [_ k v attrs]
  [attribute.views/range-input k v (merge attrs {:min 3
                                                 :max 12
                                                 :step 1
                                                 :placeholder 3})])

(defmethod attribute.hierarchy/description [:regular-polygon :cx]
  []
  [::cx "Horizontal coordinate of the polygon's center."])

(defmethod attribute.hierarchy/description [:regular-polygon :cy]
  []
  [::cy "Vertical coordinate of the polygon's center."])

(defmethod attribute.hierarchy/description [:regular-polygon :r]
  []
  [::r "The radius of the polygon's circumcircle."])

(defmethod attribute.hierarchy/description [:regular-polygon :sides]
  []
  [::sides "The number of sides."])

(defmethod attribute.hierarchy/description [:regular-polygon :rotation]
  []
  [::rotation "The clockwise rotation of the polygon, in degrees."])

(defmethod attribute.hierarchy/initial [:regular-polygon :sides]
  []
  "3")

(defmethod attribute.hierarchy/initial [:regular-polygon :rotation]
  []
  "0")

(defmethod element.hierarchy/properties :regular-polygon
  []
  {:icon "triangle"
   :label [::label "Regular polygon"]
   :description [::description
                 "A closed shape with a configurable number of equal sides,
                  rendered as a <polygon>. The shape is defined by its center,
                  the radius of its circumcircle and the number of sides."]
   :ratio-locked true
   :attrs [:cx
           :cy
           :r
           :sides
           :rotation
           :fill
           :stroke
           :stroke-width
           :stroke-linejoin
           :stroke-dasharray
           :opacity
           :id
           :class]})

(defmethod element.hierarchy/render :regular-polygon
  [el]
  (let [pointer-handler (partial input.impl.pointer/handler! el)]
    [:polygon (merge {:points (points el)
                      :on-pointer-up pointer-handler
                      :on-pointer-down pointer-handler
                      :on-pointer-move pointer-handler}
                     (select-keys (:attrs el) [:transform
                                               :stroke
                                               :fill
                                               :stroke-width
                                               :stroke-linejoin
                                               :stroke-dasharray
                                               :opacity
                                               :id
                                               :class]))]))

(defmethod element.hierarchy/path :regular-polygon
  [el]
  (str "M" (points el) "z"))

(defmethod element.hierarchy/translate :regular-polygon
  [el [x y]]
  (-> el
      (attribute.hierarchy/update-attr :cx + x)
      (attribute.hierarchy/update-attr :cy + y)))

(defmethod element.hierarchy/scale :regular-polygon
  [el ratio pivot-point]
  (let [bbox-min (vec (take 2 (utils.element/local-bbox el)))
        center-offset (utils.math/v-sub (element.hierarchy/centroid el)
                                        bbox-min)
        pivot-point (utils.math/v-sub pivot-point center-offset)
        ratio (apply min ratio)
        offset (utils.element/scale-offset [ratio ratio] pivot-point)]
    (-> el
        (attribute.hierarchy/update-attr :r #(abs (* % ratio)))
        (element.hierarchy/translate offset))))

(defmethod element.hierarchy/rotate :regular-polygon
  [el angle pivot-point]
  (let [[cx cy] (element.hierarchy/centroid el)
        [ncx ncy] (utils.transform/rotate-point [cx cy] angle pivot-point)]
    (-> el
        (element.hierarchy/translate [(- ncx cx) (- ncy cy)])
        (attribute.hierarchy/update-attr
         :rotation
         #(utils.attribute/->fixed (mod (+ (rotation el) angle) 360))))))

(defmethod element.hierarchy/bbox :regular-polygon
  [el transform]
  (let [vs (vertices el)
        xs (map first vs)
        ys (map second vs)]
    (utils.transform/aabb transform [(apply min xs)
                                     (apply min ys)
                                     (apply max xs)
                                     (apply max ys)])))

(defmethod element.hierarchy/centroid :regular-polygon
  [el]
  (let [{{:keys [cx cy]} :attrs} el]
    (mapv utils.length/unit->px [cx cy])))

(defmethod element.hierarchy/area :regular-polygon
  [el]
  (let [{{:keys [r sides]} :attrs} el
        r (utils.length/unit->px r)
        n (int sides)]
    (* 0.5 n r r (Math/sin (/ (* 2 Math/PI) n)))))

(defmethod element.hierarchy/handles :regular-polygon
  [el]
  (let [[vertex] (vertices el)]
    [{:type :handle
      :action :edit
      :label [::r-handle "radius handle"]
      :parent (:id el)
      :position vertex
      :id :r}]))

(defmethod element.hierarchy/handle-drag :regular-polygon
  [el [x y] handle lock?]
  (if (= handle :r)
    (let [{{:keys [cx cy]} :attrs} el
          [cx cy] (mapv utils.length/unit->px [cx cy])
          point (utils.math/v-add (first (vertices el)) [x y])
          angle (utils.math/angle [cx cy] point)]
      (-> el
          (attribute.hierarchy/update-attr
           :r #(utils.attribute/->fixed (utils.math/distance [cx cy] point)))
          (attribute.hierarchy/update-attr
           :rotation
           #(utils.attribute/->fixed
             (mod (+ 90 (cond-> angle
                          lock? input.handlers/snap-angle))
                  360)))))
    el))

(defmethod element.hierarchy/render-edit :regular-polygon
  [el]
  (let [transform @(rf/subscribe [::element.subs/transform (:id el)])
        {{:keys [cx cy r]} :attrs} el
        [cx cy r] (mapv utils.length/unit->px [cx cy r])
        [vx vy] (first (vertices el))
        wpoint (partial utils.transform/point transform)
        center (wpoint [cx cy])
        edge (wpoint [vx vy])
        [label-x label-y] (wpoint [(/ (+ cx vx) 2) (/ (+ cy vy) 2)])]
    [:<>
     [utils.svg/line center edge :stroke "var(--accent-foreground)"]
     [utils.svg/line center edge :stroke-dasharray 5]
     [utils.svg/label (utils.attribute/->fixed r 2 false) {:x label-x
                                                           :y label-y}]
     [utils.svg/times center]]))

(defmethod element.hierarchy/snapping-points :regular-polygon
  [el]
  (mapv #(with-meta % {:label [::vertex "vertex"]})
        (vertices el)))
