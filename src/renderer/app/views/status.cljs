(ns renderer.app.views.status
  (:require
   ["@radix-ui/react-dropdown-menu" :as DropdownMenu]
   ["@radix-ui/react-popover" :as Popover]
   [re-frame.core :as rf]
   [renderer.action.views :as action.views]
   [renderer.app.subs :as-alias app.subs]
   [renderer.document.events :as-alias document.events]
   [renderer.document.subs :as-alias document.subs]
   [renderer.frame.events :as-alias frame.events]
   [renderer.i18n.views :as i18n.views]
   [renderer.input.subs :as-alias input.subs]
   [renderer.timeline.views :as timeline.views]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.key :as utils.key]
   [renderer.views :as views]
   [renderer.window.subs :as-alias window.subs]))

(defn coordinates
  []
  (let [[x y] @(rf/subscribe [::input.subs/local-pointer-pos])]
    [:div.flex-col.font-mono.leading-tight.mx-1.hidden
     {:class "@3xl/toolbar:flex"
      :style {:min-width "90px"}
      :dir "ltr"}
     [:div.flex.justify-between
      [:span.mr-1 "X:"] [:span (utils.attribute/->fixed x 2 false)]]
     [:div.flex.justify-between
      [:span.mr-1 "Y:"] [:span (utils.attribute/->fixed y 2 false)]]]))

(defn zoom-menu
  []
  [:> DropdownMenu/Root
   [:> DropdownMenu/Trigger
    {:title (i18n.views/t [::select-zoom "Select zoom level"])
     :side "top"
     :as-child true}
    [:button.button.flex.items-center.justify-center.px-2.font-mono
     [views/icon "chevron-up"]]]
   [:> DropdownMenu/Portal
    (->> [(:actions (action.views/deref-action-group :zoom/set))
          (:actions (action.views/deref-action-group :zoom/focus))]
         (interpose {:type :separator})
         (flatten)
         (map #(dissoc % :icon))
         (map action.views/dropdown-menu-item)
         (into [:> DropdownMenu/Content
                {:class "menu-content rounded-sm"
                 :side "top"
                 :align "end"
                 :on-key-down #(.stopPropagation %)
                 :on-escape-key-down #(.stopPropagation %)}
                [views/dropdownmenu-arrow]]))]])

(defn set-zoom
  [e v]
  (let [new-v (-> (.. e -target -value) js/parseFloat (/ 100))]
    (if (js/isNaN new-v)
      (set! (.. e -target -value) v)
      (rf/dispatch [::frame.events/set-zoom new-v]))))

(defn zoom-decimal-points
  [zoom]
  (condp > zoom
    1 2
    10 1
    0))

(defn zoom-input
  [zoom]
  (let [precision (zoom-decimal-points zoom)
        value (utils.attribute/->fixed (* 100 zoom) precision false)]
    [:input.text-right.font-mono.p-1
     {:key zoom
      :aria-label (i18n.views/t [::zoom "Zoom"])
      :type "number"
      :input-mode "decimal"
      :min "1"
      :max "10000"
      :style {:width "60px"
              :font-size "inherit"
              :appearance "textfield"}
      :default-value value
      :on-blur #(set-zoom % value)
      :on-key-down #(utils.key/down-handler % value set-zoom % value)
      :on-wheel #(rf/dispatch (if (pos? (.-deltaY %))
                                [::frame.events/zoom-out]
                                [::frame.events/zoom-in]))}]))

(defn zoom-button-group
  [zoom]
  (let [md? @(rf/subscribe [::window.subs/md?])]
    [views/button-group
     (-> :zoom/out
         action.views/deref-action
         (assoc :icon "minus")
         action.views/icon-button)

     (-> :zoom/in
         action.views/deref-action
         (assoc :icon "plus")
         action.views/icon-button)

     (when md?
       [:div.flex.hidden.items-center
        {:class "@7xl/toolbar:flex"
         :dir "ltr"}
        [zoom-input zoom]
        [:div.px-2.flex.items-center.font-mono "%"]])

     (when md? [zoom-menu])]))

(defn color-picker
  [props & children]
  [:> Popover/Root {:modal true}
   (into [:> Popover/Trigger {:as-child true}]
         children)
   [:> Popover/Portal
    [:> Popover/Content
     {:class "popover-content max-w-fit!"
      :align "start"
      :side "top"
      :align-offset (:align-offset props)
      :on-escape-key-down #(.stopPropagation %)}
     [views/color-picker props]
     [views/popover-arrow]]]])

(defn color-selectors
  []
  (let [fill @(rf/subscribe [::document.subs/attr :fill])
        stroke @(rf/subscribe [::document.subs/attr :stroke])
        dropper @(rf/subscribe [::app.subs/supported-feature? :eye-dropper])]
    [:div.flex
     {:class "gap-0.5"}
     [color-picker
      {:value fill
       :dropper dropper
       :on-commit #(rf/dispatch [::document.events/set-attr :fill %])
       :on-change #(rf/dispatch [::document.events/preview-attr :fill %])}

      [:button.button.border.border-border.button-size.rounded
       {:title (i18n.views/t [::fill-color "Pick fill color"])
        :style {:background fill}}]]

     [views/icon-button
      "swap-horizontal"
      {:class "bg-transparent!"
       :title (i18n.views/t [::swap-color "Swap fill with stroke"])
       :on-click #(rf/dispatch [::document.events/swap-colors])}]

     [color-picker
      {:value stroke
       :dropper dropper
       :on-commit #(rf/dispatch [::document.events/set-attr :stroke %])
       :on-change #(rf/dispatch [::document.events/preview-attr :stroke %])}
      [:button.relative.border.border-border.button-size.rounded-sm
       {:title (i18n.views/t [::stroke-color "Pick stroke color"])
        :style {:background stroke}}
       [:div.bg-primary.absolute.border.border-border.rounded-xs
        {:class "w-1/2 h-1/2 bottom-1/4 right-1/4"}]]]]))

(defn set-grid-step
  [e grid-step axis]
  (let [value (js/parseFloat (.. e -target -value))]
    (if (or (js/isNaN value) (< value 1))
      (set! (.. e -target -value) (get grid-step axis))
      (rf/dispatch [::document.events/set-attr :grid-step
                    (assoc grid-step axis (js/Math.floor value))]))))

(defn grid-step-input
  [grid-step axis label]
  (let [value (get grid-step axis)
        set-value #(set-grid-step % grid-step axis)]
    [:label.flex.items-center.justify-between.gap-2
     [:span label]
     [:input.text-right.font-mono.p-1.bg-secondary.w-10
      {:key value
       :dir "ltr"
       :type "number"
       :input-mode "numeric"
       :min "1"
       :step "1"
       :default-value value
       :on-blur set-value
       :on-key-down #(utils.key/down-handler % value set-value %)}]]))

(defn grid-step-options
  []
  (let [grid-step @(rf/subscribe [::document.subs/grid-step])]
    [:div.flex.flex-col.gap-1.p-2
     [grid-step-input grid-step :x (i18n.views/t [::grid-step-x "X step"])]
     [grid-step-input grid-step :y (i18n.views/t [::grid-step-y "Y step"])]]))

(defn help
  [message]
  [:div.text-xs.px-2.max-h-8.truncate.hidden.overflow-hidden
   {:class "@5xl/toolbar:flex [&>*]:truncate"
    :aria-live "polite"}
   message])

(defn root
  []
  (let [zoom @(rf/subscribe [::document.subs/zoom])
        active-tool @(rf/subscribe [::tool.subs/cached-or-active])
        help-message @(rf/subscribe [::tool.subs/help])
        help-bar @(rf/subscribe [::app.subs/help-bar])
        sm? @(rf/subscribe [::window.subs/sm?])]
    [views/toolbar
     {:class "bg-primary relative justify-center md:justify-start py-2 md:py-1
              gap-2 md:gap-1 @container/toolbar overflow-hidden"}
     (->> [[color-selectors]
           (when sm?
             (when-let [options (tool.hierarchy/tool-options active-tool)]
               [:div.hidden {:class "@lg/toolbar:flex gap-1"}
                options]))
           (when (and help-bar (seq help-message))
             [help help-message])]
          (remove nil?)
          (interpose [:div.v-divider.hidden {:class "@5xl/toolbar:flex"}])
          (into [:<>]))
     [:div.grow.hidden.md:block]
     (->> (:actions (action.views/deref-action-group :document/view))
          (keep (fn [{:keys [id]
                      :as action}]
                  (case id
                    :document-view/toggle-grid
                    [action.views/button-with-options
                     :document-view/toggle-grid
                     :document/view-grid-style
                     [action.views/dropdown-menu-item {:type :separator}]
                     [grid-step-options]]

                    [action.views/radio-icon-button action])))
          (into [:<>]))
     [action.views/button-with-options :snap/toggle :snap/options]
     [zoom-button-group zoom]
     [coordinates]
     [timeline.views/time-bar]]))
