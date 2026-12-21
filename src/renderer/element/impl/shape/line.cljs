(ns renderer.element.impl.shape.line
  "https://www.w3.org/TR/SVG/shapes.html#LineElement
   https://developer.mozilla.org/en-US/docs/Web/SVG/Reference/Element/line"
  (:require
   [clojure.string :as string]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.handlers :as input.handlers]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.matrix :as utils.matrix]))

(hierarchy/derive! :line ::element.hierarchy/shape)

(defmethod element.hierarchy/properties :line
  []
  {:icon "line"
   :label [::label "Line"]
   :description [::description
                 "The <line> element is an SVG basic shape used to create a line
                  connecting two points."]
   :attrs [:stroke
           :stroke-width
           :stroke-linecap
           :stroke-dasharray
           :opacity]})

(defmethod element.hierarchy/path :line
  [el]
  (let [{{:keys [x1 y1 x2 y2]} :attrs} el
        [x1 y1 x2 y2] (mapv utils.length/unit->px [x1 y1 x2 y2])]
    (->> ["M" x1 y1
          "L" x2 y2]
         (map #(cond-> % (number? %) utils.attribute/->fixed))
         (string/join " "))))

(defmethod element.hierarchy/handles :line
  [el]
  (let [{{:keys [x1 y1 x2 y2]} :attrs} el
        [x1 y1 x2 y2] (mapv utils.length/unit->px [x1 y1 x2 y2])]
    [{:position [x1 y1]
      :id :starting-point
      :label [::starting-point "starting point"]
      :type :handle
      :action :edit
      :parent (:id el)}
     {:position [x2 y2]
      :id :ending-point
      :label [::ending-point "ending point"]
      :type :handle
      :action :edit
      :parent (:id el)}]))

(defmethod element.hierarchy/handle-drag :line
  [el offset handle lock?]
  (let [[x y] (cond-> offset
                lock?
                (input.handlers/lock-direction))]
    (case handle
      :starting-point
      (-> el
          (attribute.hierarchy/update-attr :x1 + x)
          (attribute.hierarchy/update-attr :y1 + y))

      :ending-point
      (-> el
          (attribute.hierarchy/update-attr :x2 + x)
          (attribute.hierarchy/update-attr :y2 + y))

      el)))

(defmethod element.hierarchy/bbox :line
  [el transform]
  (let [{{:keys [x1 y1 x2 y2]} :attrs} el
        [x1 y1 x2 y2] (mapv utils.length/unit->px [x1 y1 x2 y2])
        [[x1 y1] [x2 y2]] (map (partial utils.matrix/point transform)
                               [[x1 y1] [x2 y2]])]
    [(min x1 x2) (min y1 y2) (max x1 x2) (max y1 y2)]))

(defmethod element.hierarchy/self-snapping-points :line
  [el]
  (into []
        (map (fn [{:keys [id position label]}]
               (with-meta position
                 {:label label
                  :handle-id id})))
        (element.hierarchy/handles el)))

(defmethod element.hierarchy/snapping-points :line
  [el]
  (let [{{:keys [x1 y1 x2 y2]} :attrs} el
        [x1 y1 x2 y2] (mapv utils.length/unit->px [x1 y1 x2 y2])]
    [(with-meta [x1 y1] {:label [::starting-point "starting point"]})
     (with-meta [x2 y2] {:label [::ending-point "ending point"]})]))

(defmethod element.hierarchy/transform :line
  [el matrix]
  (let [{:keys [x1 y1 x2 y2]} (:attrs el)
        px (partial mapv utils.length/unit->px)
        [x1 y1] (utils.matrix/point matrix (px [x1 y1]))
        [x2 y2] (utils.matrix/point matrix (px [x2 y2]))]
    (-> el
        (attribute.hierarchy/update-attr :x1 (constantly x1))
        (attribute.hierarchy/update-attr :y1 (constantly y1))
        (attribute.hierarchy/update-attr :x2 (constantly x2))
        (attribute.hierarchy/update-attr :y2 (constantly y2)))))
