(ns renderer.element.impl.custom.core
  (:require
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.impl.custom.arc]
   [renderer.element.impl.custom.blob]
   [renderer.element.impl.custom.brush]
   [renderer.element.impl.custom.canvas]
   [renderer.element.impl.custom.guide]
   [renderer.element.impl.custom.multiline-text]
   [renderer.element.impl.custom.regular-polygon]
   [renderer.hierarchy :as hierarchy]))

(hierarchy/derive! ::element.hierarchy/custom ::element.hierarchy/renderable)

(defmethod element.hierarchy/render-to-string ::element.hierarchy/custom
  [el]
  [element.hierarchy/render el])
