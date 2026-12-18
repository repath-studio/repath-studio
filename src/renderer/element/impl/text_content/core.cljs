(ns renderer.element.impl.text-content.core
  (:require
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.impl.text-content.text]
   [renderer.element.impl.text-content.text-node]
   [renderer.element.impl.text-content.text-path]
   [renderer.element.impl.text-content.tspan]
   [renderer.hierarchy :as hierarchy]
   [renderer.utils.matrix :as utils.matrix]))

(hierarchy/derive! ::element.hierarchy/text-content ::element.hierarchy/shape)
(hierarchy/derive! ::element.hierarchy/text-content-child
                   ::element.hierarchy/text-content)

(defmethod element.hierarchy/permitted-content ::element.hierarchy/text-content
  [_el]
  #{::element.hierarchy/animation
    ::element.hierarchy/descriptive
    ::element.hierarchy/text-content-child
    :a})

(defmethod element.hierarchy/transform ::element.hierarchy/text-content
  [el matrix]
  (if-not (utils.matrix/translation? matrix)
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [[_ _ _ _ x y] matrix]
      (-> el
          (attribute.hierarchy/update-attr :x + x)
          (attribute.hierarchy/update-attr :y + y)))))
