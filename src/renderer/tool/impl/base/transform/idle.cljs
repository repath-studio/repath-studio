(ns renderer.tool.impl.base.transform.idle
  (:require
   [malli.core :as m]
   [renderer.document.handlers :as document.handlers]
   [renderer.element.db :refer [Element]]
   [renderer.element.handlers :as element.handlers]
   [renderer.history.handlers :as history.handlers]
   [renderer.i18n.views :as i18n.views]
   [renderer.input.handlers :as input.handlers]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.db :refer [Handle State]]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.tool.impl.base.transform.core :as-alias transform]
   [renderer.tool.impl.base.transform.select :as transform.select]
   [renderer.tool.views :as tool.views]
   [renderer.utils.element :as utils.element]
   [renderer.utils.key :as utils.key]))

(defmethod tool.hierarchy/on-pointer-move [::transform/transform :idle]
  [db e]
  (let [{:keys [element]} e
        movable? (or (= (:type element) :handle)
                     (and element (not (utils.element/root? element))))
        cursor (if movable? "move" "default")]
    (cond-> db
      :always
      (-> (document.handlers/clear-hovered)
          (tool.handlers/set-cursor cursor))

      (:id element)
      (document.handlers/hover element))))

(defmethod tool.hierarchy/help [::transform/transform :idle]
  []
  (i18n.views/t [::help-idle
                 [:div "Click to select an element or drag to select by area.
                        Hold %1 to add or remove elements to selection."]]
                [[tool.views/shift-key]]))

(defn toggle-selection
  [db e]
  (let [{:keys [element timestamp]} e
        {:keys [selected id]} element]
    (-> db
        (element.handlers/toggle-selection id (:shift-key e))
        (history.handlers/finalize timestamp
                                   (if selected
                                     [::deselect-element "Deselect element"]
                                     [::select-element "Select element"])))))

(defmethod tool.hierarchy/on-pointer-down [::transform/transform :idle]
  [db e]
  (let [{:keys [button element]} e]
    (cond-> db
      element
      (assoc :clicked-element element)

      (and (= button :right) (not (:selected element)))
      (toggle-selection e))))

(defmethod tool.hierarchy/on-pointer-up [::transform/transform :idle]
  [db e]
  (-> db
      (dissoc :clicked-element)
      (toggle-selection e)))

(defn single-text-data-child?
  [db id]
  (let [children (get (element.handlers/entity db id) :children)]
    (and (= 1 (count children))
         (= :text-node (:tag (element.handlers/entity db (first children)))))))

(defmethod tool.hierarchy/on-double-click [::transform/transform :idle]
  [db e]
  (let [element (:element e)
        {:keys [timestamp tag id]} element]
    (cond
      (and (utils.element/text-container? element)
           (single-text-data-child? db id))
      (-> db
          (element.handlers/deselect id)
          (element.handlers/select
           (first (:children (element.handlers/entity db id))))
          (history.handlers/finalize timestamp
                                     [::select-element "Select element"])
          (tool.handlers/edit))

      (or (= :g tag)
          (utils.element/text-container? element))
      (-> db
          (document.handlers/ignore id)
          (element.handlers/deselect id)
          (history.handlers/finalize timestamp
                                     [::deselect-element "Deselect element"]))

      :else
      (cond-> db
        (not= :canvas tag)
        (tool.handlers/edit)))))

(m/=> drag-start->state [:-> [:or Element Handle] State])
(defn drag-start->state
  [el]
  (case (:type el)
    :element
    (if (utils.element/root? el)
      :select
      :translate)

    :handle
    (:action el)

    :idle))

(defmethod tool.hierarchy/on-drag-start [::transform/transform :idle]
  [db e]
  (let [{:keys [clicked-element state]} db
        {:keys [shift-key]} e
        {:keys [id]} clicked-element
        new-state (drag-start->state clicked-element)]
    (cond-> db
      :always
      (-> (tool.handlers/set-state new-state)
          (document.handlers/clear-hovered))

      (transform.select/selectable? clicked-element)
      (-> (element.handlers/toggle-selection id shift-key)
          (snap.handlers/delete-from-tree #{id}))

      ;; Set the pivot point for the duration of the rotate drag, since the
      ;; anchor is re-adjusted on each drag event.
      (= new-state :rotate)
      (assoc :pivot-point (element.handlers/pivot-point db))

      (not= state new-state)
      (snap.handlers/rebuild-tree))))

(defn event->arrow-key-step
  [db e]
  (let [step 10]
    (cond-> 1
      (:shift-key e) (* step)
      (input.handlers/primary-mod? db e) (/ step))))

(defn event->offset
  [db e]
  (let [arrow-key-step (event->arrow-key-step db e)]
    (case (:key e)
      "ArrowUp" [0 (- arrow-key-step)]
      "ArrowDown" [0 arrow-key-step]
      "ArrowLeft" [(- arrow-key-step) 0]
      "ArrowRight" [arrow-key-step 0]
      [0 0])))

(defmethod tool.hierarchy/on-key-down [::transform/transform :idle]
  [db e]
  (let [k (:key e)]
    (cond-> db
      (utils.key/arrow? k)
      (element.handlers/translate (event->offset db e))

      (= k "Escape")
      (-> (history.handlers/reset-state)
          (document.handlers/clear-ignored)))))

(defmethod tool.hierarchy/on-key-up [::transform/transform :idle]
  [db e]
  (let [k (:key e)]
    (cond-> db
      (utils.key/arrow? k)
      (history.handlers/finalize (:timestamp e)
                                 [::move-selection "Move selection"]))))

(defmethod tool.hierarchy/on-delete [::transform/transform :idle]
  [db]
  (element.handlers/delete db))
