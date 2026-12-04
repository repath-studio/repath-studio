(ns renderer.element.impl.custom.guide
  (:require
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.attribute.views :as attribute.views]
   [renderer.document.subs :as-alias document.subs]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.frame.subs :as-alias frame.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.handlers :as input.handlers]
   [renderer.input.impl.pointer :as input.impl.pointer]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! :guide ::element.hierarchy/custom)

(defmethod element.hierarchy/properties :guide
  []
  {:icon "ruler-straight"
   :label [::label "Guide"]
   :top-level true
   :virtual true
   :description [::element-description
                 "The <guide> element is used to create guides for aligning
                  other elements."]
   :attrs [:x
           :y
           :orientation]})

(defn default-attrs
  [attrs viewbox-bounds]
  (let [{:keys [x y orientation]} attrs
        [min-x min-y max-x max-y] viewbox-bounds
        vertical (= orientation "vertical")]
    {:x1 (if vertical x min-x)
     :y1 (if vertical min-y y)
     :x2 (if vertical x max-x)
     :y2 (if vertical max-y y)}))

(defmethod element.hierarchy/render :guide
  [el]
  (let [zoom @(rf/subscribe [::document.subs/zoom])
        hovered? @(rf/subscribe [::element.subs/hovered? (:id el)])
        pointer-handler (partial input.impl.pointer/handler! el)
        viewbox-bounds @(rf/subscribe [::frame.subs/viewbox-bounds])
        guides? @(rf/subscribe [::document.subs/attr :guides])
        guides-locked? @(rf/subscribe [::document.subs/attr :guides-locked])
        attrs (default-attrs (:attrs el) viewbox-bounds)]
    (when guides?
      [:g
       (when-not guides-locked?
         [:line (merge attrs
                       {:on-pointer-up pointer-handler
                        :on-pointer-down pointer-handler
                        :on-pointer-move pointer-handler
                        :pointer-events "all"
                        :shape-rendering "optimizeSpeed"
                        :stroke "transparent"
                        :stroke-width (/ 15 zoom)})])

       (when hovered?
         [:line (merge attrs {:pointer-events "none"
                              :stroke "white"
                              :stroke-width (/ 1 zoom)})])

       [:line (merge attrs
                     {:pointer-events "none"
                      :stroke-width (/ 1 zoom)
                      :stroke-dasharray (when hovered? (/ 5 zoom))
                      :stroke (if (:selected el)
                                "var(--accent)"
                                "DodgerBlue")})]])))

(defmethod element.hierarchy/render-to-string :guide [_el] nil)

(defmethod element.hierarchy/handle-drag :guide
  [el offset handle lock?]
  (let [[x y] (cond-> offset
                lock?
                (input.handlers/lock-direction))]
    (case handle
      :position
      (-> el
          (attribute.hierarchy/update-attr :x + x)
          (attribute.hierarchy/update-attr :y + y))

      el)))

(defmethod element.hierarchy/handles :guide
  [el]
  (let [{:keys [attrs]} el
        {:keys [x y]} attrs]
    [{:position [x y]
      :id :position
      :label [::position "position"]
      :type :handle
      :action :edit
      :parent (:id el)}]))

(defmethod attribute.hierarchy/description [:guide :orientation]
  []
  [::orientation-description "The orientation of the guide."])

(defmethod attribute.hierarchy/form-element [:guide :orientation]
  [_ k v attrs]
  [attribute.views/select-input k v
   (merge attrs
          {:default-value "vertical"
           :items [{:id :vertical
                    :label [::vertical "Vertical"]
                    :value "vertical"}
                   {:id :horizontal
                    :label [::horizontal "Horizontal"]
                    :value "horizontal"}]})])

(defmethod attribute.hierarchy/initial [:guide :orientation] [] "vertical")

(defmethod element.hierarchy/snapping-points :guide
  [{:keys [attrs]}]
  (let [parse #(js/parseFloat %)
        axis (if (= (:orientation attrs) "vertical") :x :y)]
    [(with-meta [(parse (:x attrs)) (parse (:y attrs))]
       {:label [::position "position"]
        :axis-only axis})]))

(defmethod element.hierarchy/transform :guide
  [el matrix]
  (if-not (utils.transform/translation? matrix)
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [[_ _ _ _ x y] matrix]
      (if (= (-> el :attrs :orientation) "vertical")
        (attribute.hierarchy/update-attr el :x + x)
        (attribute.hierarchy/update-attr el :y + y)))))
