(ns renderer.element.impl.shape.rect
  "https://www.w3.org/TR/SVG/shapes.html#RectElement
   https://developer.mozilla.org/en-US/docs/Web/SVG/Reference/Element/rect"
  (:require
   [clojure.string :as string]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.handlers :as input.handlers]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! :rect ::element.hierarchy/box)
(hierarchy/derive! :rect ::element.hierarchy/shape)

(defmethod element.hierarchy/properties :rect
  []
  {:icon "rectangle"
   :label [::label "Rectangle"]
   :description [::description
                 "The <rect> element is a basic SVG shape that draws
                  rectangles, defined by their position, width, and height.
                  The rectangles may have their corners rounded."]
   :attrs [:stroke-width
           :opacity
           :stroke
           :stroke-dasharray
           :stroke-linejoin]})

(defn clamp-radius-to-size
  [el]
  (let [{{:keys [rx ry width height]} :attrs} el
        [w h] (mapv utils.length/unit->px [width height])]
    (cond-> el
      rx (attribute.hierarchy/update-attr :rx min (/ w 2))
      ry (attribute.hierarchy/update-attr :ry min (/ h 2)))))

(defmethod element.hierarchy/handle-drag :rect
  [el offset handle lock?]
  (let [[x y] (cond-> offset
                (and (contains? #{:position :size} handle)
                     lock?)
                (input.handlers/lock-direction))
        {{:keys [width height]} :attrs} el
        [w h] (mapv utils.length/unit->px [width height])
        clamp-radius (fn [r max-size]
                       (min (max 0 r)
                            (/ (if lock?
                                 (min w h)
                                 max-size) 2)))]
    (case handle
      :position
      (-> el
          (attribute.hierarchy/update-attr :width (comp (partial max 0) -) x)
          (attribute.hierarchy/update-attr :height (comp (partial max 0) -) y)
          (attribute.hierarchy/update-attr :x + x)
          (attribute.hierarchy/update-attr :y + y)
          (clamp-radius-to-size))

      :size
      (-> el
          (attribute.hierarchy/update-attr :width (comp (partial max 0) +) x)
          (attribute.hierarchy/update-attr :height (comp (partial max 0) +) y)
          (clamp-radius-to-size))

      :rx
      (cond-> el
        :always
        (attribute.hierarchy/update-attr :rx (comp #(clamp-radius % w) -) x)

        lock?
        (update :attrs (fn [attrs] (assoc attrs :ry (:rx attrs)))))

      :ry
      (cond-> el
        :always
        (attribute.hierarchy/update-attr :ry (comp #(clamp-radius % h) +) y)

        lock?
        (update :attrs (fn [attrs] (assoc attrs :rx (:ry attrs)))))

      el)))

(defmethod element.hierarchy/handles :rect
  [el]
  (let [{{:keys [x y width height rx ry]} :attrs} el
        [x y width height rx ry] (->> [x y width height rx ry]
                                      (mapv utils.length/unit->px))
        max-x (+ x width)]
    [{:type :handle
      :action :edit
      :parent (:id el)
      :position [x y]
      :id :position
      :label [::position-handle "position handle"]}
     {:type :handle
      :action :edit
      :parent (:id el)
      :position [max-x (+ y height)]
      :id :size
      :label [::size-handle "size handle"]}
     {:type :handle
      :action :edit
      :rounded true
      :parent (:id el)
      :position [(- max-x rx) y]
      :id :rx
      :label [::rx-handle "x radius handle"]}
     {:type :handle
      :action :edit
      :rounded true
      :parent (:id el)
      :position [max-x (+ y ry)]
      :id :ry
      :label [::ry-handle "y radius handle"]}]))

(defmethod element.hierarchy/path :rect
  [el]
  (let [{{:keys [x y width height rx ry]} :attrs} el
        [x y width height] (mapv utils.length/unit->px [x y width height])
        rx (utils.length/unit->px (if (and (not rx) ry) ry rx))
        ry (utils.length/unit->px (if (and (not ry) rx) rx ry))
        rx (if (> rx (/ width 2)) (/ width 2) rx)
        ry (if (> ry (/ height 2)) (/ height 2) ry)
        curved? (and (> rx 0) (> ry 0))
        y2-full (+ y height)
        x2-full (+ x width)
        [x1 y1] (utils.math/v-add [x y] [rx ry])
        [x2 y2] (utils.math/v-sub [x2-full y2-full] [rx ry])
        [krx kry] (utils.math/v-mul [rx ry] utils.math/KAPPA)]
    (cond-> []
      :always (conj "M" x1 y
                    "L" x2 y)
      curved? (conj "C" (+ x2 krx) y x2-full (- y1 kry) x2-full y1)
      :always (conj "L" x2-full y2)
      curved? (conj "C" x2-full (+ y2 kry) (+ x2 krx) y2-full x2 y2-full)
      :always (conj "L" x1 y2-full)
      curved? (conj "C" (- x1 krx) y2-full x (+ y2 kry) x y2)
      curved? (conj "L" x y1)
      curved? (conj "C" x (- y1 kry) (- x1 krx) y x1 y)
      :always (conj "z")
      :always (->> (map #(cond-> % (number? %) utils.attribute/->fixed))
                   (string/join " ")))))

(defmethod element.hierarchy/bbox :rect
  [el transform]
  (let [{{:keys [x y width height stroke-width stroke]} :attrs} el
        [x y width height stroke-width] (->> [x y width height stroke-width]
                                             (mapv utils.length/unit->px))
        padding (if stroke (/ stroke-width 2) 0)]
    (->> [(- x padding) (- y padding) (+ x width padding) (+ y height padding)]
         (utils.transform/aabb transform))))

(defmethod element.hierarchy/transform :rect
  [el matrix]
  (if-not (or (utils.transform/axis-aligned? matrix)
              (utils.transform/antidiagonal? matrix))
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [[a b c d _e _f] matrix
          swapped? (utils.transform/antidiagonal? matrix)
          {:keys [x y width height rx ry stroke-width]} (:attrs el)
          [x y w h stroke-width] (mapv utils.length/unit->px
                                       [x y width height stroke-width])
          [rx-px ry-px] (mapv #(some-> % utils.length/unit->px) [rx ry])
          padding (if stroke-width
                    (/ (utils.length/unit->px stroke-width) 2)
                    0)
          update-size (fn [ratio size]
                        (- (* (+ size stroke-width) (abs ratio)) stroke-width))
          [ax ay] (utils.transform/point matrix [(- x padding) (- y padding)])
          [bx by] (utils.transform/point matrix
                                         [(+ x w padding) (+ y h padding)])
          [w-ratio h-ratio] (if swapped? [c b] [a d])
          [w-src h-src] (if swapped? [h w] [w h])
          [rx-src ry-src] (if swapped? [ry-px rx-px] [rx-px ry-px])]
      (cond-> el
        :always
        (-> (attribute.hierarchy/update-attr
             :x (constantly (+ (min ax bx) padding)))
            (attribute.hierarchy/update-attr
             :y (constantly (+ (min ay by) padding)))
            (attribute.hierarchy/update-attr
             :width (constantly (update-size w-ratio w-src)))
            (attribute.hierarchy/update-attr
             :height (constantly (update-size h-ratio h-src))))
        rx (attribute.hierarchy/update-attr
            :rx (constantly (abs (* w-ratio rx-src))))
        ry (attribute.hierarchy/update-attr
            :ry (constantly (abs (* h-ratio ry-src))))))))
