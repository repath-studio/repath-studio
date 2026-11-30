(ns renderer.attribute.impl.angle
  "https://developer.mozilla.org/en-US/docs/Web/SVG/Content_type#angle"
  (:require
   ["@radix-ui/react-popover" :as Popover]
   [re-frame.core :as rf]
   [reagent.core :as reagent]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.attribute.views :as attribute.views]
   [renderer.element.events :as-alias element.events]
   [renderer.element.hierarchy :as-alias element.hierarchy]
   [renderer.i18n.views :as i18n.views]
   [renderer.utils.math :as utils.math]
   [renderer.views :as views]))

(defn snap-angle
  [deg]
  (mod (* 15 (js/Math.round (/ deg 15))) 360))

(defn pointer->angle
  [e]
  (when-let [rect (.getBoundingClientRect (.-currentTarget e))]
    (let [center [(+ (.-left rect) (/ (.-width rect) 2))
                  (+ (.-top rect) (/ (.-height rect) 2))]
          deg (-> (utils.math/angle center [(.-clientX e) (.-clientY e)])
                  (+ 90)
                  (mod 360))]
      (js/Math.round deg))))

(defn key->angle
  [e v]
  (let [step (if (.-shiftKey e) 10 1)]
    (case (.-key e)
      ("ArrowUp" "ArrowRight")
      (mod (+ v step) 360)

      ("ArrowDown" "ArrowLeft")
      (mod (- v step) 360)

      "PageUp"
      (mod (+ v 10) 360)

      "PageDown"
      (mod (- v 10) 360)

      "Home"
      0

      "End"
      359

      nil)))

(defn event-angle
  [e]
  (when-let [deg (pointer->angle e)]
    (if (.-ctrlKey e) (snap-angle deg) deg)))

(defn slider-props
  [deg]
  {:role "slider"
   :tab-index 0
   :dir "ltr"
   :title (i18n.views/t [::pick-angle "Pick angle"])
   :aria-label (i18n.views/t [::pick-angle "Pick angle"])
   :aria-valuemin 0
   :aria-valuemax 360
   :aria-valuenow deg
   :class ["outline-none"
           "focus-visible:outline-2"
           "focus-visible:outline-offset-2"
           "focus-visible:outline-primary"]})

(defn dial
  [deg size thickness]
  (let [c (/ size 2)
        r (/ (- size thickness) 2)
        rad (/ (* deg Math/PI) 180)
        circumference (* 2 Math/PI r)]
    [:svg {:width size
           :height size
           :overflow "visible"
           :style {:display "block"}}
     [:circle {:cx c
               :cy c
               :r r
               :fill "none"
               :stroke-width thickness
               :class "stroke-secondary"}]
     [:circle {:cx c
               :cy c
               :r r
               :fill "none"
               :stroke-width thickness
               :stroke-linecap "round"
               :stroke-dasharray (str (* (/ deg 360) circumference)
                                      " " circumference)
               :transform (str "rotate(-90 " c " " c ")")
               :class "stroke-foreground-muted"}]
     [:circle {:cx (+ c (* r (Math/sin rad)))
               :cy (- c (* r (Math/cos rad)))
               :r (+ 3 (/ thickness 2))
               :class "fill-foreground-hovered"}]
     [:text {:x c
             :y c
             :font-size 14
             :text-anchor "middle"
             :dominant-baseline "central"
             :class "fill-current fill-foreground-hovered"}
      (str deg "°")]]))

(defn circular-slider
  [{:keys [value on-change on-commit size thickness]
    :or {size 100
         thickness 8}}]
  (reagent/with-let [dragging? (atom false)]
    (let [deg (if (js/isNaN value) 0 value)
          pick #(when-let [deg (event-angle %)] (on-change deg))
          commit #(do (reset! dragging? false)
                      (when-let [deg (event-angle %)] (on-commit deg)))
          key-down #(when-let [deg (key->angle % value)]
                      (.preventDefault %)
                      (.stopPropagation %)
                      (on-change deg))]
      [:div.relative.cursor-pointer.touch-none.rounded-full
       (assoc (slider-props deg)
              :on-pointer-down
              #(do (.preventDefault %)
                   (.setPointerCapture (.-currentTarget %) (.-pointerId %))
                   (reset! dragging? true)
                   (pick %))
              :on-pointer-move #(when @dragging? (pick %))
              :on-pointer-up commit
              :on-pointer-cancel #(reset! dragging? false)
              :on-key-down key-down
              :on-blur #(when-not (js/isNaN deg) (on-commit deg)))
       [dial deg size thickness]])))

(defmethod attribute.hierarchy/form-element [::element.hierarchy/element
                                             ::angle]
  [_ k v attrs]
  (let [value (js/parseFloat v)
        value (if (js/isNaN value) 0 value)]
    [:div.flex.gap-px.w-full
     [attribute.views/form-input k v attrs]
     [:> Popover/Root {:modal true}
      [:> Popover/Trigger
       {:title (i18n.views/t [::pick-angle "Pick angle"])
        :class "form-control-button"}
       [views/icon "degrees"]]
      [:> Popover/Portal
       [:> Popover/Content
        {:sideOffset 5
         :class "popover-content"
         :align "end"
         :on-escape-key-down #(.stopPropagation %)}
        [:div.p-3
         [circular-slider
          {:value value
           :on-change #(rf/dispatch [::element.events/preview-attr k (str %)])
           :on-commit #(rf/dispatch [::element.events/set-attr k (str %)])}]]
        [views/popover-arrow]]]]]))
