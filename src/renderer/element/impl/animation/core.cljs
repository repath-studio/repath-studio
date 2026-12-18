(ns renderer.element.impl.animation.core
  "https://svgwg.org/specs/animations/#AnimationElements"
  (:require
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.impl.animation.animate]
   [renderer.element.impl.animation.animate-motion]
   [renderer.element.impl.animation.animate-transform]
   [renderer.element.impl.animation.set]
   [renderer.element.views :as element.views]
   [renderer.hierarchy :as hierarchy]))

(hierarchy/derive! ::element.hierarchy/animation ::element.hierarchy/element)

(defmethod element.hierarchy/render ::element.hierarchy/animation
  [el]
  (let [{:keys [children tag attrs]} el]
    [tag attrs
     (for [id children]
       ^{:key id}
       [element.views/render-child id])]))

(defmethod element.hierarchy/permitted-content ::element.hierarchy/animation
  [_el]
  #{::element.hierarchy/descriptive})
