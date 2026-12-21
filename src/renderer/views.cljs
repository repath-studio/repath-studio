(ns renderer.views
  "A collection of stateless reusable ui components.
   Avoid using subscriptions to keep the components pure."
  (:require
   ["@codemirror/commands" :refer [defaultKeymap indentWithTab
                                   insertNewlineAndIndent]]
   ["@codemirror/language" :refer [syntaxHighlighting defaultHighlightStyle]]
   ["@codemirror/state" :refer [Compartment Prec]]
   ["@codemirror/theme-one-dark" :refer [oneDark oneDarkHighlightStyle]]
   ["@codemirror/view" :refer [EditorView basicSetup keymap]]
   ["@lezer/highlight" :refer [highlightCode]]
   ["@radix-ui/react-dropdown-menu" :as DropdownMenu]
   ["@radix-ui/react-hover-card" :as HoverCard]
   ["@radix-ui/react-popover" :as Popover]
   ["@radix-ui/react-scroll-area" :as ScrollArea]
   ["@radix-ui/react-select" :as Select]
   ["@radix-ui/react-slider" :as Slider]
   ["@radix-ui/react-switch" :as Switch]
   ["@radix-ui/react-tooltip" :as Tooltip]
   ["react" :as react]
   ["sonner" :refer [Toaster]]
   ["tailwind-merge" :refer [twMerge]]
   ["vaul" :refer [Drawer]]
   [clojure.string :as string]
   [reagent.core :as reagent]
   [renderer.i18n.views :as i18n.views]
   [renderer.icon.views :as icon.views]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.codemirror :as utils.codemirror]
   [renderer.utils.color :as utils.color]
   [renderer.utils.key :as utils.key]
   [renderer.utils.math :as utils.math]))

(defn merge-with-class
  [& props]
  (-> (apply merge props)
      (assoc :class (->> (map :class props)
                         (flatten)
                         (apply twMerge)))))

(defn icon
  [id & {:as props}]
  (when-let [path (icon.views/path id)]
    [:svg (merge-with-class {:class "fill-current"
                             :viewBox "0 0 17 17"
                             :width "17"
                             :height "17"}
                            props)
     path]))

(defn kbd
  [k & {:as props}]
  [:span (merge-with-class {:class ["font-bold text-2xs bg-overlay rounded-sm
                                     p-1 uppercase text-foreground-muted"]}
                           props) k])

(defn icon-button
  [icon-name {:as props}]
  [:button
   (merge-with-class {:class ["button flex justify-center rounded-sm"
                              "items-center"]}
                     props)
   [icon icon-name]])

(defn tag
  [content & {:keys [on-remove remove-label]}]
  [:div.flex.items-center.gap-2.bg-overlay.rounded.py-1
   {:class "px-1.5"}
   content
   (when on-remove
     [icon-button "times"
      {:on-click on-remove
       :title (or remove-label (i18n.views/t [::remove "Remove"]))
       :class "button-size-sm text-foreground-muted"}])])

(defn loading-indicator []
  [icon "spinner" {:class "animate-spin"}])

(defn switch
  [label props]
  [:div.inline-flex.items-center.gap-2
   [:label.bg-transparent
    {:for (:id props)}
    label]
   [:> Switch/Root
    (merge-with-class
     {:class ["bg-overlay relative rounded-full w-10 h-6"
              "data-[state=checked]:bg-accent data-disabled:opacity-50"]
      :dir "ltr"}
     props)
    [:> Switch/Thumb
     {:class ["block bg-primary rounded-full shadow-sm w-5 h-5"
              "will-change-transform transition-transform translate-x-0.5"
              "data-[state=checked]:translate-x-[18px]"]}]]])

(defn slider
  [props]
  [:> Slider/Root
   (merge-with-class
    {:class "relative flex items-center select-none w-full touch-none h-full"
     :on-pointer-move #(.stopPropagation %)}
    props)
   [:> Slider/Track {:class "relative h-1 bg-secondary flex-1"}
    [:> Slider/Range {:class "absolute h-full bg-foreground-muted"}]]
   [:> Slider/Thumb {:class ["flex shadow-sm h-5 w-2 rounded-xs"
                             "bg-foreground-hovered"
                             "data-disabled:bg-foreground-muted"]
                     :aria-label (i18n.views/t [::resize-thumb
                                                "Resize panel thumb"])}]])

(defn radio-icon-button
  [icon-name active props]
  [icon-button icon-name
   (merge-with-class {:class ["active:overlay" (when active "accent")]
                      :aria-pressed active}
                     props)])

(defn tooltip-icon-button
  [icon-name label props]
  [:> Tooltip/Root
   [:> Tooltip/Trigger
    {:as-child true}
    [:span [icon-button icon-name props]]]
   [:> Tooltip/Portal
    [:> Tooltip/Content
     {:class "tooltip-content pointer-events-none"
      :side-offset 5
      :side "top"
      :on-escape-key-down #(.stopPropagation %)}
     label]]])

(defn scroll-area
  [& more]
  (let [props (when (map? (first more)) (first more))
        children (if props (rest more) more)]
    [:> ScrollArea/Root
     {:class "overflow-hidden w-full h-full"}
     (into [:> ScrollArea/Viewport
            (merge-with-class {:class "w-full h-full [&>div]:block!"}
                              props)] children)

     [:> ScrollArea/Scrollbar
      {:class "flex touch-none p-0.5 select-none w-2.5"
       :orientation "vertical"}
      [:> ScrollArea/Thumb
       {:class "relative flex-1 bg-overlay rounded-full"}]]

     [:> ScrollArea/Scrollbar
      {:class "flex touch-none p-0.5 select-none flex-col h-2.5"
       :orientation "horizontal"}
      [:> ScrollArea/Thumb
       {:class "relative flex-1 bg-overlay rounded-full"}]]

     [:> ScrollArea/Corner]]))

(defn popover-arrow []
  [:> Popover/Arrow {:class "fill-primary stroke-border"}])

(defn hovercard-arrow []
  [:> HoverCard/Arrow {:class "fill-primary stroke-border"}])

(defn dropdownmenu-arrow []
  [:> DropdownMenu/Arrow {:class "fill-primary stroke-border"}])

(defn dropdown
  [trigger-content dropdown-items & {:as content-props}]
  [:> DropdownMenu/Root
   [:> DropdownMenu/Trigger {:as-child true} trigger-content]
   [:> DropdownMenu/Portal
    (into [:> DropdownMenu/Content
           (merge {:side "bottom"
                   :align "start"
                   :position "popper"
                   :class "menu-content rounded-sm select-content"
                   :on-key-down #(.stopPropagation %)
                   :on-escape-key-down #(.stopPropagation %)}
                  content-props)
           [dropdownmenu-arrow]]
          dropdown-items)]])

(defn select-arrow []
  [:> Select/Arrow {:class "fill-primary stroke-border"}])

(def cm-theme
  (clj->js {"&"
            {:backgroundColor "transparent"
             :fontSize "var(--text-xs)"}

            ".cm-content"
            {:color "var(--foreground-default)"
             :caretColor "var(--foreground-hovered)"}

            ".cm-gutters"
            {:backgroundColor "var(--primary)"
             :color "var(--foreground-muted)"
             :border "none"}

            "&.cm-focused .cm-matchingBracket"
            {:backgroundColor "transparent"
             :color "var(--foreground-hovered)"}

            "&.cm-focused .cm-nonmatchingBracket"
            {:backgroundColor "transparent"
             :color "var(--foreground-hovered)"}}))

(def cm-defaults
  [(.of keymap defaultKeymap)
   (.of keymap indentWithTab)
   (.-lineWrapping EditorView)
   (syntaxHighlighting defaultHighlightStyle)
   (.of keymap #js {:key "Shift-Enter"
                    :run insertNewlineAndIndent})])

(defn cm-editor
  [value {:keys [extensions theme-mode
                 on-blur on-change on-keyup on-keydown on-paste]}]
  (let [cm (reagent/atom nil)
        updating? (atom false)
        ref (react/createRef)
        theme-compartment (Compartment.)
        theme (fn [mode] (if (= mode :dark) oneDark #js []))
        dynamic-extensions [(.theme EditorView cm-theme)
                            (.of theme-compartment (theme theme-mode))
                            (.of EditorView.updateListener
                                 (fn [^js change]
                                   (when (and on-change
                                              (not @updating?)
                                              (.-docChanged change))
                                     (on-change change))))
                            (.high Prec (.domEventHandlers
                                         EditorView
                                         #js {:keydown on-keydown
                                              :keyup on-keyup
                                              :blur on-blur
                                              :paste on-paste}))]]
    (reagent/create-class
     {:component-did-mount
      (fn [_this]
        (let [dom-el (.-current ref)
              view (EditorView.
                    (clj->js {:doc value
                              :parent dom-el
                              :extensions (cond-> dynamic-extensions
                                            :always (-> (conj cm-defaults)
                                                        (into basicSetup))
                                            extensions (conj extensions))}))]
          (reset! cm view)
          (utils.codemirror/set-value @cm value)))

      :component-did-update
      (fn [this _]
        (let [value (second (reagent/argv this))
              options (last (reagent/argv this))
              {:keys [theme-mode]} options]
          (when (and @cm (not= (.. @cm -state -doc toString) value))
            (reset! updating? true)
            (utils.codemirror/set-value @cm value)
            (reset! updating? false)
            (.dispatch @cm #js {:selection
                                #js {:anchor (utils.codemirror/get-length
                                              @cm)}}))
          (.dispatch @cm #js {:effects (.reconfigure theme-compartment
                                                     (theme theme-mode))})))

      :reagent-render
      (fn [] [:div {:ref ref}])})))

(defn theme-highlighters
  [theme-mode]
  (if (= theme-mode :light)
    #js [defaultHighlightStyle]
    #js [oneDarkHighlightStyle defaultHighlightStyle]))

(defn highlight-piece
  [i [text class]]
  (cond->> text
    (seq class)
    (into [:span {:key i
                  :class class}])))

(defn static-highlight
  "https://lezer.codemirror.net/examples/highlight/#running-a-highlighter"
  [text theme-mode parser & {:as props}]
  (let [tree (.parse parser text)
        pieces (atom [])]
    (highlightCode text tree (theme-highlighters theme-mode)
                   (fn [piece classes]
                     (swap! pieces conj [(str piece) (str classes)]))
                   (fn [] (swap! pieces conj ["\n" nil])))
    [:pre
     (merge-with-class {:class "p-0 m-0"} props)
     (map-indexed highlight-piece @pieces)]))

(defn toaster
  [theme]
  [:> Toaster
   {:theme theme
    :closeButton true
    :duration js/Infinity
    :toastOptions {:classNames {:toast "bg-primary! border! border-border!
                                        shadow-md! p-4! rounded-md! select-text"
                                :closeButton "right-0! left-auto! bg-primary!
                                              h-6! w-6! transform-none!
                                              translate-x-1/2! -translate-y-1/2!
                                              rounded-sm! border! border-border!
                                              hover:text-foreground-hovered!
                                              text-foreground!"
                                :title "text-foreground-hovered!"
                                :description "text-foreground! text-xs
                                              overflow-y-auto! max-h-20"}}
    :icons {:success
            (reagent/as-element [icon "success" {:class "text-success"}])
            :error
            (reagent/as-element [icon "error" {:class "text-error"}])
            :warning
            (reagent/as-element [icon "warning" {:class "text-warning"}])
            :info
            (reagent/as-element [icon "info"])}}])

(defn toolbar
  [& more]
  (let [has-props (map? (first more))
        children (if has-props (rest more) more)
        props (if has-props (first more) {})]
    (into [:div (merge-with-class {:class "flex gap-1 p-1 items-center"} props)]
          children)))

(defn button-group
  [& children]
  (into [:div {:class ["flex *:rounded-sm *:border *:border-border"
                       "*:outline-inset"
                       "[&>*:not(:first-child)]:rounded-l-none"
                       "[&>*:not(:last-child)]:border-r-0"
                       "[&>*:not(:last-child)]:rounded-r-none"

                       "rtl:[&>*:first-child]:rounded-r-sm!"
                       "rtl:[&>*:first-child]:border-r!"
                       "rtl:[&>*:last-child]:rounded-l-sm!"

                       "rtl:[&>*:not(:last-child)]:rounded-l-none"
                       "rtl:[&>*:not(:first-child)]:border-r-0"
                       "rtl:[&>*:not(:first-child)]:rounded-r-none"]}]
        children))

(defn drawer
  [props & children]
  (reagent/with-let [snap (reagent/atom "320px")]
    [:> Drawer.Root
     {:direction "bottom"
      :modal (= @snap "640px")
      :snapPoints #js ["320px" "640px"]
      :activeSnapPoint @snap
      :handleOnly true
      :setActiveSnapPoint #(reset! snap %)}
     [:> Drawer.Trigger
      {:class ["button p-1 rounded h-auto flex flex-col flex-1 text-2xs gap-1"
               "overflow-hidden items-center"]}
      [icon (:icon props)]
      [:span.truncate.w-full (i18n.views/t (:label props))]]
     (when (= @snap "640px")
       [:> Drawer.Overlay
        {:class "fixed inset-0 bg-backdrop animate-in fade-in"}])
     [:> Drawer.Portal
      [:> Drawer.Content
       {:class ["inset-0 fixed z-0 outline-none bg-secondary flex shadow-lg"
                "flex-col items-center top-auto px-safe rounded-t-xl"
                "h-full overflow-hidden gap-px"]
        :style {:margin (str "0 - env(safe-area-inset-right) "
                             "0 - env(safe-area-inset-left)")
                :box-shadow (str "0 -10px 15px -3px "
                                 "var(--tw-shadow-color, rgb(0 0 0 / 0.1)), "
                                 "0 -4px 6px -4px "
                                 "var(--tw-shadow-color, rgb(0 0 0 / 0.1))")}}
       [:div
        [:> Drawer.Handle
         {:class "bg-primary! w-dvh! h-7! flex! items-center m-0! rounded-none!
                  after:mx-auto after:my-3 after:w-12 after:h-1.5
                  after:rounded-full after:bg-overlay"}]]
       [:> Drawer.Title
        {:class "sr-only"}
        (i18n.views/t (:label props))]
       (let [height (str (- (js/parseInt @snap) 31) "px")
             style {:height height
                    :transition "height 0.5s cubic-bezier(0.32, 0.72, 0, 1)"}]
         (into [:div.flex.overflow-hidden.w-full.pb-safe
                {:style style}]
               children))]]]))

(defn color-selection-gradient
  [hue]
  (str "linear-gradient(0deg, rgba(0,0,0,1), rgba(0,0,0,0)), "
       "linear-gradient(90deg, rgba(255,255,255,1), rgba(2, 2, 2, 0)), "
       (-> (utils.color/hsl->color hue 1 0.5)
           (utils.color/->css))))

(defn selection-top-lightness
  [x]
  (+ 0.5 (* 0.5 (- 1 x))))

(defn selection-position
  [saturation lightness]
  [saturation (- 1 (/ lightness (selection-top-lightness saturation)))])

(defn selection-color
  [node event {:keys [hue alpha notation]}]
  (when-let [^js rect (.getBoundingClientRect node)]
    (let [x (utils.math/clamp (/ (- (.-clientX event) (.-left rect))
                                 (.-width rect))
                              0 1)
          y (utils.math/clamp (/ (- (.-clientY event) (.-top rect))
                                 (.-height rect))
                              0 1)]
      (-> (utils.color/hsl->color hue x
                                  (* (selection-top-lightness x) (- 1 y)))
          (utils.color/set-alpha notation alpha)))))

(defn selection-key-event
  [rect e [x y]]
  (let [step (if (.-shiftKey e) 0.1 0.01)
        [dx dy] (case (.-key e)
                  "ArrowLeft" [-1 0]
                  "ArrowRight" [1 0]
                  "ArrowUp" [0 -1]
                  "ArrowDown" [0 1]
                  [0 0])]
    (when (or (not (zero? dx)) (not (zero? dy)))
      (.preventDefault e)
      (.stopPropagation e)
      #js {:clientX (+ (.-left rect)
                       (* (+ x (* dx step)) (.-width rect)))
           :clientY (+ (.-top rect)
                       (* (+ y (* dy step)) (.-height rect)))})))

(defn color-selection-keyboard-handlers
  [key-event update-position on-change on-commit]
  {:on-key-down (fn [e]
                  (when-let [event (key-event e)]
                    (update-position event on-change)))
   :on-key-up (fn [e]
                (when-let [event (key-event e)]
                  (update-position event on-commit)))})

(defn color-selection-pointer-handlers
  [{:keys [node dragging? update-position on-change on-commit]}]
  {:on-pointer-down (fn [e]
                      (.preventDefault e)
                      (.setPointerCapture (.-current node) (.-pointerId e))
                      (reset! dragging? true)
                      (update-position e on-change))
   :on-pointer-move (fn [e]
                      (when @dragging?
                        (update-position e on-change)))
   :on-pointer-up (fn [e]
                    (reset! dragging? false)
                    (update-position e on-commit))
   :on-pointer-cancel (fn [e]
                        (reset! dragging? false)
                        (update-position e on-commit))})

(defn color-selection
  [{:keys [color notation on-change on-commit]}]
  (reagent/with-let [dragging? (atom false)]
    (let [[hue saturation lightness] (.hsl color)
          hue (if (js/isNaN hue) 0 hue)
          alpha (.alpha color)
          ctx {:hue hue
               :alpha alpha
               :notation notation}
          node (react/createRef)
          position (selection-position saturation lightness)
          update-position
          (fn [event cb]
            (some-> (.-current node)
                    (selection-color event ctx)
                    (cb)))
          key-event
          (fn [e]
            (some-> (.-current node)
                    (.getBoundingClientRect)
                    (selection-key-event e position)))]
      [:div.relative.size-full.cursor-crosshair.touch-none.h-40
       (merge {:ref node
               :role "slider"
               :tab-index 0
               :aria-label (i18n.views/t [::pick-color "Pick color"])
               :aria-valuemin 0
               :aria-valuemax 100
               :aria-valuenow (int (* 100 (first position)))
               :aria-valuetext (i18n.views/t
                                [::saturation-lightness
                                 "%1% saturation, %2% lightness"]
                                [(int (* 100 (first position)))
                                 (int (* 100 lightness))])
               :style {:background (color-selection-gradient hue)}}
              (color-selection-keyboard-handlers key-event update-position
                                                 on-change on-commit)
              (color-selection-pointer-handlers
               {:node node
                :dragging? dragging?
                :update-position update-position
                :on-change on-change
                :on-commit on-commit}))
       [:div.absolute.h-4.w-4.rounded-full.border-2.border-white
        {:class "-translate-x-1/2 -translate-y-1/2 pointer-events-none"
         :style {:left (str (* 100 (first position)) "%")
                 :top (str (* 100 (second position)) "%")
                 :box-shadow "0 0 0 1px rgba(0,0,0,0.5)"}}]])))

(def hue-track-colors
  ["#ff0000"
   "#ffff00"
   "#00ff00"
   "#00ffff"
   "#0000ff"
   "#ff00ff"
   "#ff0000"])

(defn hue-slider
  [{:keys [color notation on-change on-commit]}]
  (let [hue (first (.hsl color))]
    [:> Slider/Root
     {:class "relative flex h-4 w-full touch-none px-1 data-disabled:opacity-50"
      :max 359
      :disabled (js/isNaN hue)
      :step 1
      :value [(if (js/isNaN hue) 0 hue)]
      :on-value-change (fn [[v]]
                         (on-change (utils.color/set-hue color notation v)))
      :on-value-commit (fn [[v]]
                         (on-commit (utils.color/set-hue color notation v)))
      :on-pointer-move #(.stopPropagation %)}
     [:> Slider/Track
      {:class "relative my-0.5 h-3 grow"
       :style {:background (str "linear-gradient(90deg, "
                                (string/join ", " hue-track-colors)
                                ")")}}]
     [:> Slider/Thumb
      {:class "block h-4 w-2 bg-foreground-hovered"
       :title (i18n.views/t [::adjust-hue "Adjust hue"])}]]))

(defn alpha-slider
  [{:keys [color notation on-change on-commit]}]
  [:> Slider/Root
   {:class "relative flex h-4 w-full touch-none px-1"
    :max 1
    :step 0.01
    :value [(.alpha color)]
    :on-value-change (fn [[v]]
                       (on-change (utils.color/set-alpha color notation v)))
    :on-value-commit (fn [[v]]
                       (on-commit (utils.color/set-alpha color notation v)))
    :on-pointer-move #(.stopPropagation %)}
   [:> Slider/Track
    {:class "relative my-0.5 h-3 grow"
     :style {:background (str "repeating-conic-gradient(transparent 0 25%,"
                              "var(--foreground-disabled) 0 50%)"
                              "50% / 12px 12px")}}
    [:div.absolute.inset-0
     {:style {:background (str "linear-gradient(90deg, transparent, "
                               (.css (.alpha color 1)) ")")}}]
    [:> Slider/Range
     {:class "absolute h-full bg-transparent"}]]
   [:> Slider/Thumb
    {:class "block h-4 w-2 bg-foreground-hovered"
     :title (i18n.views/t [::adjust-opacity "Adjust opacity"])}]])

(defn eye-dropper-button
  [{:keys [notation on-commit value]}]
  [icon-button "eye-dropper"
   {:class "my-1!"
    :title (i18n.views/t [::pick-color "Pick color"])
    :on-click #(-> (js/EyeDropper.)
                   (.open)
                   (.then (fn [^js result]
                            (some-> (.-sRGBHex result)
                                    (utils.color/string->color value)
                                    (utils.color/->css notation)
                                    (on-commit))))
                   (.catch (fn [_])))}])

(defn color-notation-select
  [{:keys [color notation on-change]}]
  [:> Select/Root
   {:value notation
    :on-value-change (fn [notation]
                       (on-change (utils.color/->css color notation)))}
   [:> Select/Trigger
    {:class "button px-2 rounded-sm shrink-0"
     :title (i18n.views/t [::select-color-type "Select color type"])}
    [:div
     [:> Select/Value ""]
     [:> Select/Icon [icon "chevron-down"]]]]
   [:> Select/Portal
    [:> Select/Content
     {:class "menu-content rounded-sm select-content"
      :on-key-down #(.stopPropagation %)
      :on-escape-key-down #(.stopPropagation %)}
     [:> Select/ScrollUpButton
      {:class "select-scroll-button"}
      [icon "chevron-up"]]
     (->> utils.color/supported-notations
          (map (fn [format]
                 [:> Select/Item
                  {:value format
                   :class "menu-item px-2!"}
                  [:> Select/ItemText
                   (string/upper-case format)]]))
          (into [:> Select/Viewport {:class "select-viewport"}]))
     [:> Select/ScrollDownButton
      {:class "select-scroll-button"}
      [icon "chevron-down"]]]]])

(defn set-color-channel-value
  [e {:keys [value color notation channel on-commit]}]
  (let [raw (.. e -target -value)
        new-value (cond-> raw
                    (not= channel "hex")
                    (js/parseFloat raw))]
    (if-not (utils.color/valid-channel-value? channel raw)
      (set! (.. e -target -value) value)
      (-> (case channel
            "alpha" (.alpha color new-value)
            "hex" (utils.color/string->color new-value value)
            (utils.color/set-channel color notation channel new-value))
          (utils.color/->css notation)
          (on-commit)))))

(defn color-channel-input
  [{:keys [value index notation]
    :as options}]
  (let [channel (utils.color/index->channel index notation)
        value (cond-> value
                (number? value)
                (utils.attribute/->fixed 2))
        options (merge options {:value value
                                :channel channel})]
    [:div.flex.flex-col.items-center.w-full.text-2xs
     [:input.form-element.text-center.p-0!
      {:id channel
       :default-value value
       :on-blur #(set-color-channel-value % options)
       :on-key-down #(utils.key/down-handler % value
                                             set-color-channel-value options)}]
     [:label.text-foreground-muted.uppercase
      {:for channel}
      channel]]))

(defn color-channels
  [{:keys [color notation]
    :as options}]
  (->> (utils.color/channel-values color notation)
       (map-indexed (fn [index value]
                      ^{:key (str index value)}
                      [color-channel-input (merge options {:value value
                                                           :index index})]))
       (into [:div.flex.w-full.items-center.rounded-sm.gap-1])))

(defn color-picker
  [{:keys [value on-change on-commit dropper]} & children]
  (let [color (utils.color/string->color value)
        notation (utils.color/string->notation (str value))
        options {:color color
                 :notation notation
                 :on-change on-change
                 :on-commit on-commit}]
    (into [:div.flex.flex-col.gap-4.w-70.p-2.bg-primary
           {:dir "ltr"}
           [:div.flex.flex-col.gap-4
            [color-selection options]
            [:div.flex.items-center.gap-1.justify-center
             (when dropper
               [eye-dropper-button options])
             [:div.flex.flex-col.flex-1.space-between.gap-1
              [hue-slider options]
              [alpha-slider options]]]
            [:div.flex.items-center.gap-2
             [color-notation-select options]
             [color-channels options]]]]
          children)))
