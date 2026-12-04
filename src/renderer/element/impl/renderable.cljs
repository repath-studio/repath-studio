(ns renderer.element.impl.renderable
  "https://www.w3.org/TR/SVG/render.html#TermRenderableElement"
  (:require
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.utils.element :as utils.element]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! ::element.hierarchy/renderable ::element.hierarchy/element)

(defmethod element.hierarchy/render ::element.hierarchy/renderable
  [el]
  (let [{:keys [children tag attrs]} el
        child-elements @(rf/subscribe [::element.subs/filter-visible children])]
    [tag attrs (for [child child-elements]
                 ^{:key (:id child)}
                 [element.hierarchy/render child])]))

(defmethod element.hierarchy/render-to-string ::element.hierarchy/renderable
  [el]
  (let [{:keys [tag attrs title children content]} el
        child-elements @(rf/subscribe [::element.subs/filter-visible children])
        attrs (->> (utils.element/style->map attrs)
                   (remove #(empty? (str (second %))))
                   (into {}))]
    (into [tag attrs (when title [:title title]) content]
          (map element.hierarchy/render-to-string child-elements))))

(defmethod element.hierarchy/bbox ::element.hierarchy/renderable
  [el transform & more]
  (some->> (:bbox (utils.element/get-computed-styles el (first more)))
           (utils.transform/aabb transform)))

(defmethod element.hierarchy/transform ::element.hierarchy/renderable
  [el matrix]
  (attribute.hierarchy/update-attr el :transform matrix))
