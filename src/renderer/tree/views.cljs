(ns renderer.tree.views
  (:require
   ["@radix-ui/react-context-menu" :as ContextMenu]
   ["react" :as react]
   [clojure.string :as string]
   [re-frame.core :as rf]
   [reagent.core :as reagent]
   [renderer.action.views :as action.views]
   [renderer.document.events :as-alias document.events]
   [renderer.document.subs :as-alias document.subs]
   [renderer.element.events :as-alias element.events]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.element.views :as element.views]
   [renderer.events :as-alias events]
   [renderer.frame.events :as-alias frame.events]
   [renderer.i18n.views :as i18n.views]
   [renderer.tool.subs :as-alias tool.subs]
   [renderer.tree.effects :as tree.effects]
   [renderer.tree.events :as-alias tree.events]
   [renderer.utils.element :as utils.element]
   [renderer.utils.key :as utils.key]
   [renderer.views :as views]
   [renderer.window.subs :as-alias window.subs]))

(defn item-prop-toggle
  [{:keys [id state k active-icon inactive-icon active-title inactive-title]}]
  (let [title (if state active-title inactive-title)]
    [views/icon-button
     (if state
       active-icon
       inactive-icon)
     {:class ["text-inherit! bg-transparent! outline-inset!"
              "group-hover:opacity-100 focus:opacity-100 outline-inherit"
              "button-size-small rounded-xs m-0"
              (when (not state) "opacity-30 md:opacity-0")]
      :title (i18n.views/t title)
      :on-double-click #(.stopPropagation %)
      :on-click (fn [e]
                  (.stopPropagation e)
                  (rf/dispatch [::element.events/toggle-prop id k title]))}]))

(defn set-item-label!
  [e id tree-ref]
  (rf/dispatch-sync [::element.events/set-label id (.. e -target -value)])
  (when-not (.-relatedTarget e)
    (.focus (tree.effects/query-by-id id tree-ref))))

(defn label-input
  [el tag-label edit-mode? tree-ref]
  (let [{:keys [id label tag]} el]
    [:input.bg-transparent.w-full
     {:class ["font-[inherit]! leading-[inherit]!"
              (when (= :svg tag) "font-bold")]
      :default-value label
      :placeholder tag-label
      :auto-focus true
      :draggable true ; Prevents drag of parent.
      :enter-key-hint "done"
      :on-drag-start #(.preventDefault %)
      :on-focus #(.. % -target select)
      :on-key-down #(utils.key/down-handler % label set-item-label! id tree-ref)
      :on-blur (fn [e]
                 (reset! edit-mode? false)
                 (set-item-label! e id tree-ref))}]))

(defn item-label
  [el edit-mode? tree-ref]
  (let [{:keys [label visible selected tag]} el
        properties (element.hierarchy/properties tag)
        tag-label (or (some-> properties :label i18n.views/t)
                      (string/capitalize (name tag)))]
    (if @edit-mode?
      [label-input el tag-label edit-mode? tree-ref]
      [:div.flex.w-full.overflow-hidden
       [:div.truncate
        {:class [(when-not visible "opacity-60")
                 (when (= :svg tag) "font-bold")]
         :style {:cursor (when selected "text")}
         :on-double-click (fn [e]
                            (.stopPropagation e)
                            (reset! edit-mode? true))}
        (if (empty? label)
          tag-label
          label)]])))

(def drop-position (reagent/atom nil))

(def dragging? (reagent/atom false))

(def drag-image (reagent/atom nil))

(defn collapse-button-width
  [md?]
  (if md? 21 27)) ; TODO: Get from CSS variable.

(defn item-padding
  [depth has-children md?]
  (* (collapse-button-width md?)
     (cond-> depth has-children dec)))

(defn indicator-padding
  [depth md?]
  (* (collapse-button-width md?) (dec depth)))

(defn drop-zone
  [indicator target class indent]
  (let [active? (= @drop-position indicator)]
    [:div {:class (into class [(when-not @dragging? "pointer-events-none")])
           :on-drag-enter #(do (.preventDefault %)
                               (rf/dispatch [::document.events/clear-hovered])
                               (reset! drop-position indicator))
           :on-drag-over #(.preventDefault %)
           :on-drop #(do (.preventDefault %)
                         (rf/dispatch
                          (into [::element.events/move] target)))}
     (when active?
       [:div.absolute.inset-x-0.top-0
        {:class "h-0.5 bg-accent pointer-events-none"
         :style {:left indent}}])]))

(defn remove-drag-image!
  []
  (when-let [node @drag-image]
    (.remove node)
    (reset! drag-image nil)))

(defn set-drag-image!
  [e label]
  (remove-drag-image!)
  (let [node (js/document.createElement "div")
        style (.. node -style)]
    (set! (.. node -textContent) label)
    (set! (.-position style) "fixed")
    (set! (.-top style) "-1000px")
    (set! (.-fontSize style) "13px")
    (set! (.-padding style) "4px 10px")
    (set! (.-borderRadius style) "4px")
    (set! (.-backgroundColor style) "var(--overlay)")
    (set! (.-color style) "var(--foreground-default)")
    (set! (.-whiteSpace style) "nowrap")
    (.. js/document -body (appendChild node))
    (reset! drag-image node)
    (.setDragImage (.-dataTransfer e) node
                   (.-offsetX e)
                   (/ (.. node -offsetHeight) 2))))

(defn on-list-item-drag-start!
  [id selected]
  (fn [e]
    (when-not selected (rf/dispatch-sync [::element.events/select id false]))
    (reset! dragging? true)
    (set! (.. e -dataTransfer -effectAllowed) "move")
    (.. e -dataTransfer (setData "id" (str id)))
    (set-drag-image! e (element.views/selection-label))))

(defn on-list-item-drag-over!
  [e]
  (.preventDefault e)
  (when @drop-position
    (reset! drop-position nil)))

(defn on-list-item-drop!
  [id]
  (fn [e]
    (.preventDefault e)
    (when @dragging?
      (rf/dispatch [::element.events/set-parent id]))))

(defn on-list-item-drag-end!
  [_]
  (reset! dragging? false)
  (reset! drop-position nil)
  (remove-drag-image!))

(def last-focused-id (reagent/atom nil))

(defn set-last-focused-id!
  [id]
  (reset! last-focused-id id))

(defn key-down-handler
  [e id edit-mode? tree-ref]
  (case (.-code e)
    "ArrowUp"
    (do (.stopPropagation e)
        (rf/dispatch [::tree.events/focus-up id tree-ref]))

    "ArrowDown"
    (do (.stopPropagation e)
        (rf/dispatch [::tree.events/focus-down id tree-ref]))

    "ArrowLeft"
    (do (.stopPropagation e)
        (rf/dispatch [::document.events/collapse-el id]))

    "ArrowRight"
    (do (.stopPropagation e)
        (rf/dispatch [::document.events/expand-el id]))

    "Enter"
    (do (.stopPropagation e)
        (rf/dispatch [::element.events/select id (.-ctrlKey e)]))

    "Escape"
    (rf/dispatch [::tree.events/focus tree-ref])

    "Space"
    (do (.stopPropagation e)
        (rf/dispatch [::element.events/select id (.-ctrlKey e)]))

    "KeyE"
    (do (.stopPropagation e)
        (reset! edit-mode? true))

    nil))

(defn collapse-button
  [id collapsed]
  [views/icon-button
   (if collapsed "chevron-right" "chevron-down")
   {:title (if collapsed "expand" "collapse")
    :class ["bg-transparent! text-inherit! rtl:scale-x-[-1] outline-inset! m-0"
            "outline-inherit button-size-small rounded-xs"]
    :on-double-click #(.stopPropagation %)
    :on-click #(do (.stopPropagation %)
                   (rf/dispatch [::document.events/toggle-el-collapsed id]))}])

(defn item-toggles
  [{:keys [id locked visible]}]
  [{:id id
    :state locked
    :k :locked
    :active-icon "lock"
    :inactive-icon "unlock"
    :active-title [::unlock "Unlock"]
    :inactive-title [::lock "Lock"]}
   {:id id
    :state (not visible)
    :k :visible
    :active-icon "eye-closed"
    :inactive-icon "eye"
    :active-title [::show "Show"]
    :inactive-title [::hide "Hide"]}])

(defn on-list-item-click!
  [id tree-ref]
  (fn [e]
    (.stopPropagation e)
    (if (.-shiftKey e)
      (rf/dispatch-sync [::tree.events/select-range
                         @last-focused-id id tree-ref])
      (do (rf/dispatch [::element.events/select id (.-ctrlKey e)])
          (reset! last-focused-id id)))))

(defn on-list-item-pointer-down!
  [id selected]
  (fn [e]
    (when (and (= (.-button e) 2) (not selected))
      (rf/dispatch [::element.events/select
                    id (.-ctrlKey e)]))))

(defn on-list-item-ref-update!
  [selected]
  (fn [this]
    (when (and this selected)
      (rf/dispatch [::events/scroll-into-view this])
      (set-last-focused-id! (.getAttribute this "data-id")))))

(defn list-item-icon
  [{:keys [visible]
    :as el}]
  (when-let [icon (:icon (utils.element/properties el))]
    [views/icon icon {:class ["shrink-0" (when-not visible "opacity-60")]}]))

(defn list-item-button
  [el {:keys [depth collapsed hovered tree-ref]}]
  (let [{:keys [id selected children]} el
        md? @(rf/subscribe [::window.subs/md?])
        padding (item-padding depth (seq children) md?)]
    (reagent/with-let [edit-mode? (reagent/atom false)]
      [:div.button.flex.px-1.items-center.text-start.group
       {:class [tree.effects/item-class
                "hover:bg-overlay outline-inset"
                (when selected "accent")
                (when (and hovered (not @drop-position)) "bg-overlay")
                (when-not md? "h-10")]
        :tab-index 0
        :data-id (str id)
        :on-double-click #(rf/dispatch [::frame.events/pan-to-element id])
        :on-pointer-enter #(rf/dispatch [::document.events/set-hovered-id id])
        :ref (on-list-item-ref-update! selected)
        :draggable true
        :on-key-down #(key-down-handler % id edit-mode? tree-ref)
        :on-drag-start (on-list-item-drag-start! id selected)
        :on-drag-enter #(do (.preventDefault %)
                            (rf/dispatch [::document.events/set-hovered-id id]))
        :on-drag-over on-list-item-drag-over!
        :on-drag-end on-list-item-drag-end!
        :on-drop (on-list-item-drop! id)
        :on-pointer-down (on-list-item-pointer-down! id selected)
        :on-click (on-list-item-click! id tree-ref)}
       [:div.shrink-0 {:style {:flex-basis padding}}]
       [:div.flex-1.flex.items-center.justify-between.w-full.overflow-hidden
        (when (seq children)
          [collapse-button id collapsed])
        [:div.flex-1.overflow-hidden.flex.items-center
         {:class "gap-1.5"}
         [list-item-icon el]
         [item-label el edit-mode? tree-ref]]
        (->> (item-toggles el)
             (map item-prop-toggle)
             (into [:<>]))]])))

(defn item [el depth elements tree-ref]
  (let [{:keys [selected children id]} el
        has-children (seq children)
        md? @(rf/subscribe [::window.subs/md?])
        indicator (indicator-padding depth md?)
        hovered-ids @(rf/subscribe [::document.subs/hovered-ids])
        collapsed-ids @(rf/subscribe [::document.subs/collapsed-ids])
        collapsed (contains? collapsed-ids id)]
    [:li.relative {:class (when selected "bg-overlay")
                   :role "menuitem"}
     [list-item-button el {:depth depth
                           :collapsed collapsed
                           :hovered (contains? hovered-ids id)
                           :tree-ref tree-ref}]
     [drop-zone id [id :before]
      ["absolute inset-x-0 top-0 z-10 h-1.5"] indicator]
     (when (and has-children (not collapsed))
       [:ul {:role "menu"}
        (for [el (mapv (fn [k] (get elements k)) (reverse children))]
          ^{:key (:id el)}
          [item el (inc depth) elements tree-ref])])]))

(defn inner-sidebar-render
  [root-children elements]
  (let [ref (react/createRef)
        root-el (-> root-children first :id)]
    [:div.flex.flex-1.bg-primary.h-full.overflow-hidden
     {:class [;; When the tree is hovered, ignore the hovered class of the
              ;; elements, if the element itself is not also hovered.
              (str "hover:**:[&."
                   tree.effects/item-class
                   "]:not-hover:bg-inherit")
              "focus-visible:outline-default focus-visible:outline-inset"]
      :on-click #(rf/dispatch [::element.events/deselect-all])
      :tab-index 0
      :ref ref
      :on-key-down #(case (.-code %)
                      "ArrowUp"
                      (do (.stopPropagation %)
                          (rf/dispatch [::tree.events/focus-last ref]))

                      "ArrowDown"
                      (do (.stopPropagation %)
                          (rf/dispatch [::tree.events/focus-first ref]))

                      nil)}
     [views/scroll-area
      [:ul.overflow-hidden.w-full
       {:role "menu"
        :on-pointer-leave #(rf/dispatch [::document.events/clear-hovered])}
       (for [el (reverse root-children)]
         ^{:key (:id el)}
         [item el 1 elements ref])
       ;; Tail inserts at root level, which has no nesting indent.
       (when root-el
         [drop-zone ::tail [root-el :after] ["relative h-4"] 0])]]]))

(defn inner-sidebar []
  (let [idle? @(rf/subscribe [::tool.subs/idle?])
        root-children @(rf/subscribe [::element.subs/root-children])
        elements @(rf/subscribe [::document.subs/elements])]
    (if idle?
      [inner-sidebar-render root-children elements]
      (reagent/with-let [root-children root-children
                         elements elements]
        [inner-sidebar-render root-children elements]))))

(defn root
  []
  [:> ContextMenu/Root
   [:> ContextMenu/Trigger
    {:class "flex h-full w-full overflow-hidden"}
    [inner-sidebar]]
   [:> ContextMenu/Portal
    (->> [:edit/clipboard
          :object/grouping
          :object/locking
          :object/animate
          :animate/easing
          :object/entity]
         (map (comp :actions action.views/deref-action-group))
         (interpose {:type :separator})
         (flatten)
         (map action.views/context-menu-item)
         (into [:> ContextMenu/Content
                {:class "menu-content context-menu-content"
                 :on-key-down #(.stopPropagation %)
                 :on-escape-key-down #(.stopPropagation %)}]))]])
