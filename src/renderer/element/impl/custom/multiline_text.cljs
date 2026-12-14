(ns renderer.element.impl.custom.multiline-text
  "A custom element that supports multiple lines, rendered as <tspan> children
   of a root <text> element."
  (:require
   ["@codemirror/view" :refer [EditorView placeholder]]
   [clojure.string :as string]
   [re-frame.core :as rf]
   [reagent.core :as reagent]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.effects :as-alias effects]
   [renderer.element.handlers :as element.handlers]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.impl.text-content.text-node :as text-node]
   [renderer.element.subs :as-alias element.subs]
   [renderer.element.views :as element.views]
   [renderer.hierarchy :as hierarchy]
   [renderer.history.handlers :as history.handlers]
   [renderer.input.impl.pointer :as input.impl.pointer]
   [renderer.theme.subs :as-alias theme.subs]
   [renderer.tool.events :as-alias tool.events]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.bounds :as utils.bounds]
   [renderer.utils.dom :as utils.dom]
   [renderer.utils.element :as utils.element]
   [renderer.utils.font :as utils.font]
   [renderer.utils.length :as utils.length]
   [renderer.utils.transform :as utils.transform]
   [renderer.views :as views]))

(hierarchy/derive! :multiline-text ::element.hierarchy/custom)

(def render-attr-keys
  [:x :y :transform :fill :stroke :stroke-width :font-family :font-size
   :font-weight :font-style :opacity :id :class])

(defn content
  [el]
  (get-in el [:attrs :content] ""))

(defn split-lines
  [s]
  (string/split s #"\n" -1))

(defn lines
  [el]
  (map #(if (empty? %) "\u00a0" %) (split-lines (content el))))

(defn blank?
  [s]
  (string/blank? (string/replace s "\u00a0" " ")))

(defn line-count
  [s]
  (count (split-lines s)))

(defn line-spacing
  [{:keys [tag attrs]}]
  (or (utils.transform/->number (:line-spacing attrs))
      (some-> (utils.attribute/initial-memo tag :line-spacing)
              (utils.transform/->number))))

(defn line-offset
  [el i]
  (if (zero? i)
    "0"
    (str (line-spacing el) "em")))

(defn local-bbox
  [el]
  (element.hierarchy/bbox el utils.transform/identity-transform))

(defn tspans
  [el]
  (let [{:keys [x]} (:attrs el)]
    (into []
          (map-indexed (fn [i line]
                         ^{:key i}
                         [:tspan {:x x
                                  :dy (line-offset el i)} line]))
          (lines el))))

(defmethod element.hierarchy/render :multiline-text
  [el]
  (let [editing? @(rf/subscribe [::tool.subs/editing?])
        hidden? (and (:selected el) editing?)
        pointer-handler (partial input.impl.pointer/handler! el)
        transform @(rf/subscribe [::element.subs/transform (:parent el)])]
    [:g {:cursor (when editing? "text")}
     (into [:text (merge (select-keys (:attrs el) render-attr-keys)
                         {:style (when hidden? {:visibility "hidden"})
                          :on-pointer-up pointer-handler
                          :on-pointer-down pointer-handler
                          :on-pointer-move pointer-handler})]
           (tspans el))
     [element.views/ghost-bbox el transform]]))

(defmethod element.hierarchy/render-to-string :multiline-text
  [el]
  (into [:text (select-keys (:attrs el) render-attr-keys)] (tspans el)))

(defn measure-tspan
  [el i line]
  (let [tspan (.createElementNS js/document utils.dom/svg-ns "tspan")]
    (.setAttribute tspan "x" (str (or (-> el :attrs :x) 0)))
    (.setAttribute tspan "dy" (line-offset el i))
    (.appendChild tspan (.createTextNode js/document line))
    tspan))

(defn measure-dom
  [el]
  (let [{:keys [attrs]} el
        dom (.createElementNS js/document utils.dom/svg-ns "text")]
    (doseq [[k v] [["x" (:x attrs)]
                   ["y" (:y attrs)]
                   ["font-family" (:font-family attrs)]
                   ["font-size" (:font-size attrs)]
                   ["font-weight" (:font-weight attrs)]
                   ["font-style" (:font-style attrs)]]]
      (when (some? v)
        (.setAttribute dom k (str v))))
    (doseq [[i line] (map-indexed vector (lines el))]
      (.appendChild dom (measure-tspan el i line)))
    dom))

(defmethod element.hierarchy/bbox :multiline-text
  [el transform]
  (when-not (blank? (content el))
    (when-let [svg (utils.dom/get-canvas-element)]
      (let [dom (measure-dom el)]
        (.appendChild svg dom)
        (let [bbox (some-> (utils.bounds/dom-el->bbox dom)
                           (->> (utils.transform/aabb transform)))]
          (.remove dom)
          bbox)))))

(defmethod element.hierarchy/centroid :multiline-text
  [el]
  (some-> el local-bbox utils.bounds/center))

(defmethod element.hierarchy/area :multiline-text
  [el]
  (when-let [[min-x min-y max-x max-y] (local-bbox el)]
    (* (- max-x min-x) (- max-y min-y))))

(defmethod element.hierarchy/snapping-points :multiline-text
  [el]
  (when-let [[min-x min-y max-x max-y] (local-bbox el)]
    (mapv #(with-meta % {:label [::corner "corner"]})
          [[min-x min-y] [max-x min-y] [max-x max-y] [min-x max-y]])))

(defmethod element.hierarchy/transform :multiline-text
  [el matrix]
  (if-not (utils.transform/translation? matrix)
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [[_ _ _ _ x y] matrix]
      (-> el
          (attribute.hierarchy/update-attr :x + x)
          (attribute.hierarchy/update-attr :y + y)))))

(defmethod element.hierarchy/path :multiline-text
  [el]
  (when-not (blank? (content el))
    (let [{:keys [attrs]} el
          {:keys [x y font-family]} attrs
          {:keys [font-size font-style font-weight]}
          (utils.element/get-computed-styles el)
          [x y font-size] (mapv utils.length/unit->px [x y font-size])
          props {:x x
                 :y y
                 :font-size font-size
                 :line-height (* font-size (line-spacing el))}
          content-lines (-> (content el)
                            (string/replace "\u00a0" " ")
                            (split-lines))]
      (some-> (utils.font/fetch-font-data font-family font-style font-weight)
              (.then #(utils.font/font-data->lines-path-data!
                       % content-lines props))))))

(defmethod attribute.hierarchy/description [:multiline-text :content]
  []
  [::content-description "The text content."])

(defmethod attribute.hierarchy/description [:multiline-text :line-spacing]
  []
  [::line-spacing-description
   "The distance between baselines, as a multiple of the font size."])

(defmethod attribute.hierarchy/initial [:multiline-text :line-spacing]
  []
  "1.2")

(defmethod element.hierarchy/properties :multiline-text
  []
  {:icon "type"
   :label [::label "Multiline text"]
   :description [::description
                 "A text element that supports multiple lines rendered as tspan
                  children of the root text."]
   :attrs [:x
           :y
           :content
           :line-spacing
           :font-family
           :font-size
           :font-weight
           :font-style
           :fill
           :stroke
           :stroke-width
           :opacity
           :id
           :class]})

(defn focus-at-end
  [node]
  (when node
    (rf/dispatch [::tool.events/set-state :type])
    (let [length (.. node -value -length)]
      (.setSelectionRange node length length))))

(defn textarea
  [el styles lines-count line-height]
  (let [value (string/replace (content el) "\u00a0" " ")]
    [:textarea
     {:key (:id el)
      :default-value value
      :auto-focus true
      :spell-check false
      :on-pointer-down #(.stopPropagation %)
      :on-pointer-up #(.stopPropagation %)
      :on-change #(reset! lines-count (line-count (.. % -target -value)))
      :on-blur #(rf/dispatch [::set-content (:id el) (text-node/get-text %)])
      :on-key-down #(do (.stopPropagation %)
                        (when (= (.-key %) "Escape")
                          (.blur (.-target %))))
      :ref focus-at-end
      :style (merge (text-node/input-style styles
                                           (:fill styles)
                                           (* @lines-count line-height))
                    {:white-space "pre"
                     :resize "none"
                     :overflow "hidden"
                     :line-height (str line-height "px")})}]))

(defmethod element.hierarchy/render-edit :multiline-text
  [el]
  (reagent/with-let [lines-count (reagent/atom (line-count (content el)))]
    (let [{:keys [x y]} (:attrs el)
          [x y] (mapv utils.length/unit->px [x y])
          ;; Font and colour are inherited from the canvas css, so the input
          ;; can't take them from the element's attrs.
          styles (utils.element/get-computed-styles el)
          font-size (utils.length/unit->px (:font-size styles))
          line-height (* font-size (line-spacing el))
          ascent (or (first (text-node/text-metrics (:font-family styles)
                                                    font-size))
                     font-size)
          transform @(rf/subscribe [::element.subs/transform (:id el)])]
      [:foreignObject
       {:x x
        :y (- y ascent)
        :width "1000vw"
        :height (+ (* @lines-count line-height) ascent)
        :transform (utils.transform/->str transform)}
       [textarea el styles lines-count line-height]])))

(def history-create [::create-multiline-text "Create multiline text"])
(def history-remove [::remove-multiline-text "Remove multiline text"])
(def history-set-content [::set-content "Set text content"])

(defn update-content
  [db id s]
  (if (blank? s)
    (element.handlers/delete db id)
    (element.handlers/update-el db id assoc-in [:attrs :content] s)))

(defn set-content
  [db id s now]
  (let [previous (get-in (element.handlers/entity db id) [:attrs :content] "")]
    (-> (update-content db id s)
        (history.handlers/finalize now (cond
                                         (blank? s) history-remove
                                         (blank? previous) history-create
                                         :else history-set-content)))))

(rf/reg-event-fx
 ::set-content
 [(rf/inject-cofx ::effects/now)]
 (fn [{:keys [db now]} [_ id s]]
   {:db (-> (set-content db id s now)
            (tool.handlers/deactivate))
    ::effects/focus-canvas nil}))

(rf/reg-event-fx
 ::set-attr-content
 [(rf/inject-cofx ::effects/now)]
 (fn [{:keys [db now]} [_ s]]
   {:db (-> (reduce #(update-content %1 %2 s) db
                    (element.handlers/selected-ids db))
            (history.handlers/finalize now
                                       (if (blank? s)
                                         history-remove
                                         history-set-content)))}))

(defmethod attribute.hierarchy/form-element [:multiline-text :content]
  [_ k v {:keys [disabled]}]
  (let [theme-mode @(rf/subscribe [::theme.subs/computed-mode])]
    [:div.w-full.bg-primary
     {:class ["px-1.5 py-px"
              (when disabled "*:opacity-50")]}
     [views/cm-editor
      (string/replace (or v "") "\u00a0" " ")
      {:on-blur #(rf/dispatch [::set-attr-content
                               (-> (.. %2 -state -doc toString)
                                   (string/replace " " "\u00a0"))])
       :on-keydown #(.stopPropagation %)
       :on-keyup #(.stopPropagation %)
       :theme-mode theme-mode
       :extensions [(placeholder (when-not v "text"))
                    (EditorView.contentAttributes.of
                     #js {:id (name k)
                          :aria-label "Multiline text content"})]}]]))
