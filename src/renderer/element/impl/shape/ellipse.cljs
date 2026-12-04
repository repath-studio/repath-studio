(ns renderer.element.impl.shape.ellipse
  "https://www.w3.org/TR/SVG/shapes.html#EllipseElement
   https://developer.mozilla.org/en-US/docs/Web/SVG/Reference/Element/ellipse"
  (:require
   [clojure.string :as string]
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.tool.impl.element.core :as-alias element.core]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.svg :as utils.svg]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! :ellipse ::element.hierarchy/shape)

(defmethod element.hierarchy/properties :ellipse
  []
  {:icon "ellipse"
   :label [::label "Ellipse"]
   :description [::description
                 "The <ellipse> element is an SVG basic shape, used to create
                  ellipses based on a center coordinate, and both their x and
                  y radius."]
   :attrs [:stroke-width
           :opacity
           :stroke
           :stroke-dasharray]})

(defmethod element.hierarchy/bbox :ellipse
  [el transform]
  (let [{{:keys [cx cy rx ry stroke-width stroke]} :attrs} el
        rx (or rx ry)
        ry (or ry rx)
        [cx cy rx ry stroke-width] (->> [cx cy rx ry stroke-width]
                                        (map utils.length/unit->px))
        [a b c d _e _f] transform
        [center-x center-y] (utils.transform/point transform [cx cy])
        rx (cond-> rx stroke (+ (/ stroke-width 2)))
        ry (cond-> ry stroke (+ (/ stroke-width 2)))
        half-x (Math/sqrt (+ (* a a rx rx) (* c c ry ry)))
        half-y (Math/sqrt (+ (* b b rx rx) (* d d ry ry)))]
    [(- center-x half-x) (- center-y half-y)
     (+ center-x half-x) (+ center-y half-y)]))

(defmethod element.hierarchy/path :ellipse
  [el]
  (let [{{:keys [cx cy rx ry]} :attrs} el
        rx (or rx ry)
        ry (or ry rx)
        [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])
        [krx kry] (utils.math/v-mul [rx ry] utils.math/KAPPA)]
    (->> ["M" (+ cx rx) cy
          "C" (+ cx rx) (+ cy kry) (+ cx krx) (+ cy ry) cx (+ cy ry)
          "S" (- cx rx) (+ cy kry) (- cx rx) cy
          "S" (- cx krx) (- cy ry) cx (- cy ry)
          "S" (+ cx rx) (- cy kry) (+ cx rx) cy
          "z"]
         (map #(cond-> % (number? %) utils.attribute/->fixed))
         (string/join " "))))

(defmethod element.hierarchy/area :ellipse
  [el]
  (let [{{:keys [rx ry]} :attrs} el
        rx (or rx ry)
        ry (or ry rx)
        [rx ry] (map utils.length/unit->px [rx ry])]
    (* Math/PI rx ry)))

(defmethod element.hierarchy/handle-drag :ellipse
  [el [x y] handle _lock?]
  (let [{{:keys [rx ry]} :attrs} el]
    (case handle
      :rx (attribute.hierarchy/update-attr el (if rx :rx :ry) #(abs (+ % x)))
      :ry (attribute.hierarchy/update-attr el (if ry :ry :rx) #(abs (- % y)))
      el)))

(defmethod element.hierarchy/handles :ellipse
  [el]
  (let [{{:keys [cx cy rx ry]} :attrs} el
        [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])]
    [{:type :handle
      :action :edit
      :parent (:id el)
      :position [(+ cx rx) cy]
      :id :rx
      :label [::rx-handle "x radius handle"]}
     {:type :handle
      :action :edit
      :parent (:id el)
      :position [cx (- cy ry)]
      :id :ry
      :label [::ry-handle "y radius handle"]}]))

(defmethod element.hierarchy/render-edit :ellipse
  [el]
  (let [transform @(rf/subscribe [::element.subs/transform (:id el)])
        {{:keys [cx cy rx ry]} :attrs} el
        [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])
        wpoint (partial utils.transform/point transform)
        center (wpoint [cx cy])
        edge-x (wpoint [(+ cx rx) cy])
        edge-y (wpoint [cx (- cy ry)])
        [rx-label-x rx-label-y] (wpoint [(+ cx (/ rx 2)) cy])
        [ry-label-x ry-label-y] (wpoint [cx (- cy (/ ry 2))])]
    [:g ::edit-handles
     [utils.svg/times center]

     [utils.svg/line center edge-x :stroke "var(--accent-foreground)"]
     [utils.svg/line center edge-y :stroke "var(--accent-foreground)"]

     [utils.svg/line center edge-x :stroke-dasharray 5]
     [utils.svg/line center edge-y :stroke-dasharray 5]

     [utils.svg/label (utils.attribute/->fixed rx 2 false) {:x rx-label-x
                                                            :y rx-label-y}]

     [utils.svg/label (utils.attribute/->fixed ry 2 false) {:x ry-label-x
                                                            :y ry-label-y}]]))

(defmethod element.hierarchy/snapping-points :ellipse
  [el]
  (let [{{:keys [cx cy rx ry]} :attrs} el
        rx (or rx ry)
        ry (or ry rx)
        [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])]
    (mapv #(with-meta % {:label [::element.core/edge "edge"]})
          [[(- cx rx) cy]
           [(+ cx rx) cy]
           [cx (- cy ry)]
           [cx (+ cy ry)]])))

(defmethod element.hierarchy/transform :ellipse
  [el matrix]
  (if-not (or (utils.transform/axis-aligned? matrix)
              (utils.transform/antidiagonal? matrix))
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [[a b c d _e _f] matrix
          swapped? (utils.transform/antidiagonal? matrix)
          {:keys [cx cy rx ry stroke-width]} (:attrs el)
          [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])
          [cx cy] (utils.transform/point matrix [cx cy])
          padding (/ (utils.length/unit->px stroke-width) 2)
          update-size (fn [ratio size]
                        (- (* (+ size padding) (abs ratio)) padding))
          [rx-ratio ry-ratio] (if swapped? [c b] [a d])
          [rx-src ry-src] (if swapped? [ry rx] [rx ry])]
      (-> el
          (attribute.hierarchy/update-attr :cx (constantly cx))
          (attribute.hierarchy/update-attr :cy (constantly cy))
          (attribute.hierarchy/update-attr
           :rx (constantly (update-size rx-ratio rx-src)))
          (attribute.hierarchy/update-attr
           :ry (constantly (update-size ry-ratio ry-src)))))))
