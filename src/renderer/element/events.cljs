(ns renderer.element.events
  (:require
   [clojure.string :as string]
   [config :as config]
   [re-frame.core :as rf]
   [renderer.app.events :as-alias app.events]
   [renderer.document.events :as-alias document.events]
   [renderer.effects :as-alias effects]
   [renderer.element.effects :as-alias element.effects]
   [renderer.element.handlers :as element.handlers]
   [renderer.history.events :refer [finalize]]
   [renderer.tool.handlers :as tool.handlers]
   [renderer.tool.hierarchy :as tool.hierarchy]
   [renderer.utils.extra :refer [rpartial]]))

(rf/reg-event-db
 ::select
 [(finalize (fn [[_ _id additive]]
              (if additive
                [[::modify-selection "Modify selection"]]
                [[::select-element "Select element"]])))]
 (fn [db [_ id additive]]
   (element.handlers/toggle-selection db id additive)))

(rf/reg-event-db
 ::select-ids
 [(finalize [::select-elements "Select elements"])]
 (fn [db [_ ids]]
   (-> (rpartial element.handlers/assoc-prop :selected true)
       (reduce (element.handlers/deselect db) ids))))

(rf/reg-event-db
 ::toggle-prop
 [(finalize (fn [[_ _id _k explanation]] [explanation]))]
 (fn [db [_ id k _explanation]]
   (element.handlers/update-prop db id k not)))

(rf/reg-event-db
 ::set-label
 [(finalize [::set-label "Set label"])]
 (fn [db [_ id v]]
   (element.handlers/assoc-prop db id :label v)))

(rf/reg-event-db
 ::lock
 [(finalize [::lock "Lock"])]
 (fn [db _]
   (element.handlers/assoc-prop db :locked true)))

(rf/reg-event-db
 ::unlock
 [(finalize [::unlock "Unlock"])]
 (fn [db _]
   (element.handlers/assoc-prop db :locked false)))

(rf/reg-event-db
 ::set-attr
 [(finalize (fn [[_ k]] [[::set "Set %1"] [(name k)]]))]
 (fn [db [_ k v]]
   (element.handlers/set-attr db k v)))

(rf/reg-event-db
 ::remove-attr
 [(finalize (fn [[_ k]] [[::remove "Remove %1"] [(name k)]]))]
 (fn [db [_ k]]
   (element.handlers/dissoc-attr db k)))

(rf/reg-event-db
 ::update-attr
 [(finalize (fn [[_ k]] [[::update "Update %1"] [(name k)]]))]
 (fn [db [_ k f & more]]
   (-> (apply rpartial element.handlers/update-attr k f more)
       (reduce db (element.handlers/selected-ids db)))))

(rf/reg-event-db
 ::preview-attr
 (fn [db [_ k v]]
   (element.handlers/set-attr db k v)))

(rf/reg-event-db
 ::delete
 [(finalize [::delete "Delete"])]
 (fn [db _]
   (tool.hierarchy/on-delete db)))

(rf/reg-event-db
 ::deselect-all
 [(finalize [::deselect-all "Deselect all"])]
 (fn [db _]
   (element.handlers/deselect db)))

(rf/reg-event-db
 ::select-all
 [(finalize [::select-all "Select all"])]
 (fn [db _]
   (element.handlers/select-all db)))

(rf/reg-event-db
 ::select-same-tags
 [(finalize [::select-same-tags "Select same tags"])]
 (fn [db _]
   (element.handlers/select-same-tags db)))

(rf/reg-event-db
 ::invert-selection
 [(finalize [::invert-selection "Invert selection"])]
 (fn [db _]
   (element.handlers/invert-selection db)))

(rf/reg-event-db
 ::raise
 [(finalize [::raise "Raise"])]
 (fn [db _]
   (element.handlers/update-index db inc)))

(rf/reg-event-db
 ::lower
 [(finalize [::lower "Lower"])]
 (fn [db _]
   (element.handlers/update-index db dec)))

(rf/reg-event-db
 ::raise-to-top
 [(finalize [::raise-to-top "Raise to top"])]
 (fn [db _]
   (element.handlers/update-index db (fn [_i sibling-count]
                                       (dec sibling-count)))))

(rf/reg-event-db
 ::lower-to-bottom
 [(finalize [::lower-to-bottom "Lower to bottom"])]
 (fn [db _]
   (element.handlers/update-index db (constantly 0))))

(rf/reg-event-db
 ::align-left
 [(finalize [::align-left "Align left"])]
 (fn [db _]
   (element.handlers/align db :left)))

(rf/reg-event-db
 ::center-horizontally
 [(finalize [::center-horizontally "Center horizontally"])]
 (fn [db _]
   (element.handlers/align db :center-horizontal)))

(rf/reg-event-db
 ::align-right
 [(finalize [::align-right "Align right"])]
 (fn [db _]
   (element.handlers/align db :right)))

(rf/reg-event-db
 ::align-top
 [(finalize [::align-top "Align top"])]
 (fn [db _]
   (element.handlers/align db :top)))

(rf/reg-event-db
 ::center-vertically
 [(finalize [::center-vertically "Center vertically"])]
 (fn [db _]
   (element.handlers/align db :center-vertical)))

(rf/reg-event-db
 ::align-bottom
 [(finalize [::align-bottom "Align bottom"])]
 (fn [db _]
   (element.handlers/align db :bottom)))

(rf/reg-event-fx
 ::paste
 (fn [_ _]
   {:fx [[::effects/clipboard-read
          {:on-success [::paste-data]
           :on-error [::app.events/toast-error]}]]}))

(rf/reg-event-fx
 ::paste-data
 [(finalize [::paste "Paste"])]
 (fn [{:keys [db]} [_ data]]
   (when (= (:state db) :idle)
     (if (vector? data)
       {:dispatch-n (mapv (fn [{:keys [file]}]
                            [::import-file
                             nil file (tool.handlers/snapped-position db)])
                          data)}
       {:db (element.handlers/paste db data)}))))

(rf/reg-event-fx
 ::paste-in-place
 (fn [_ _]
   {:fx [[::effects/clipboard-read
          {:on-success [::paste-data-in-place]
           :on-error [::app.events/toast-error]}]]}))

(rf/reg-event-db
 ::paste-data-in-place
 [(finalize [::paste-in-place "Paste in place"])]
 (fn [db [_ data]]
   (when (= (:state db) :idle)
     (element.handlers/paste-in-place db data))))

(rf/reg-event-fx
 ::paste-styles
 (fn [_ _]
   {:fx [[::effects/clipboard-read
          {:on-success [::paste-data-styles]
           :on-error [::app.events/toast-error]}]]}))

(rf/reg-event-db
 ::paste-data-styles
 [(finalize [::paste-styles "Paste styles"])]
 (fn [db [_ data]]
   (when (= (:state db) :idle)
     (element.handlers/paste-styles db data))))

(rf/reg-event-db
 ::duplicate
 [(finalize [::duplicate "Duplicate"])]
 (fn [db _]
   (element.handlers/duplicate db)))

(rf/reg-event-db
 ::translate
 [(finalize [::translate "Translate"])]
 (fn [db [_ offset]]
   (element.handlers/translate db offset)))

(rf/reg-event-db
 ::place
 [(finalize [::place "Place"])]
 (fn [db [_ position]]
   (element.handlers/place db position)))

(rf/reg-event-db
 ::scale
 [(finalize [::scale "Scale"])]
 (fn [db [_ ratio]]
   (element.handlers/scale db ratio)))

(rf/reg-event-db
 ::rotate
 [(finalize [::rotate "Rotate"])]
 (fn [db [_ angle]]
   (element.handlers/rotate db angle)))

(rf/reg-event-db
 ::rotate-clockwise
 [(finalize [::rotate-clockwise "Rotate 90° clockwise"])]
 (fn [db _]
   (element.handlers/rotate db 90)))

(rf/reg-event-db
 ::rotate-counterclockwise
 [(finalize [::rotate-counterclockwise "Rotate 90° counterclockwise"])]
 (fn [db _]
   (element.handlers/rotate db -90)))

(rf/reg-event-db
 ::flip-horizontal
 [(finalize [::flip-horizontally "Flip horizontally"])]
 (fn [db _]
   (element.handlers/flip db :horizontal)))

(rf/reg-event-db
 ::flip-vertical
 [(finalize [::flip-vertically "Flip vertically"])]
 (fn [db _]
   (element.handlers/flip db :vertical)))

(defn path-fx
  [db on-success]
  (when (= (:state db) :idle)
    {:db (tool.handlers/deactivate db)
     ::element.effects/->path
     {:data (element.handlers/pathable db)
      :entities (element.handlers/entities db)
      :on-success on-success
      :on-error [::app.events/toast-error]}}))

(rf/reg-event-fx
 ::->path
 (fn [{:keys [db]}]
   (path-fx db [::finalize->path])))

(rf/reg-event-db
 ::finalize->path
 [(finalize [::object-to-path "Object to path"])]
 (fn [db [_ elements]]
   (let [ids (element.handlers/text-content-child-ids db (mapv :id elements))
         db (reduce element.handlers/swap db elements)]
     (element.handlers/delete-ids db ids))))

(rf/reg-event-fx
 ::stroke->path
 (fn [{:keys [db]}]
   (path-fx db [::finalize-stroke->path])))

(rf/reg-event-db
 ::finalize-stroke->path
 [(finalize [::stroke-to-path "Stroke to path"])]
 (fn [db [_ elements]]
   (let [ids (element.handlers/text-content-child-ids db (mapv :id elements))
         db (-> (reduce element.handlers/swap db elements)
                (element.handlers/stroke->path))]
     (element.handlers/delete-ids db ids))))

(rf/reg-event-fx
 ::boolean-operation
 (fn [{:keys [db]} [_ operation]]
   (when (and (= (:state db) :idle)
              (seq (rest (element.handlers/selected db))))
     {:db (tool.handlers/deactivate db)
      ::element.effects/->path
      {:data (element.handlers/selected db)
       :entities (element.handlers/entities db)
       :on-success (case operation
                     :unite [::finalize-boolean-unite]
                     :intersect [::finalize-boolean-intersect]
                     :subtract [::finalize-boolean-subtract]
                     :exclude [::finalize-boolean-exclude]
                     :divide [::finalize-boolean-divide])
       :on-error [::app.events/toast-error]}})))

(rf/reg-event-db
 ::finalize-boolean-unite
 [(finalize [::boolean-unite "Unite"])]
 (fn [db [_ elements]]
   (-> (reduce element.handlers/swap db elements)
       (element.handlers/boolean-operation :unite))))

(rf/reg-event-db
 ::finalize-boolean-intersect
 [(finalize [::boolean-intersect "Intersect"])]
 (fn [db [_ elements]]
   (-> (reduce element.handlers/swap db elements)
       (element.handlers/boolean-operation :intersect))))

(rf/reg-event-db
 ::finalize-boolean-subtract
 [(finalize [::boolean-subtract "Subtract"])]
 (fn [db [_ elements]]
   (-> (reduce element.handlers/swap db elements)
       (element.handlers/boolean-operation :subtract))))

(rf/reg-event-db
 ::finalize-boolean-exclude
 [(finalize [::boolean-exclude "Exclude"])]
 (fn [db [_ elements]]
   (-> (reduce element.handlers/swap db elements)
       (element.handlers/boolean-operation :exclude))))

(rf/reg-event-db
 ::finalize-boolean-divide
 [(finalize [::boolean-divide "Divide"])]
 (fn [db [_ elements]]
   (-> (reduce element.handlers/swap db elements)
       (element.handlers/boolean-operation :divide))))

(rf/reg-event-db
 ::combine
 [(finalize [::combine "Combine"])]
 (fn [db _]
   (element.handlers/combine db)))

(rf/reg-event-db
 ::explode
 [(finalize [::explode "Explode"])]
 (fn [db _]
   (element.handlers/explode db)))

(rf/reg-event-db
 ::break-apart
 [(finalize [::break-apart "Break apart"])]
 (fn [db _]
   (element.handlers/break-apart db)))

(rf/reg-event-db
 ::add
 [(finalize (fn [[_ el]] [[::create "Create %1"] [(name (:tag el))]]))]
 (fn [db [_ el]]
   (element.handlers/add db el)))

(rf/reg-event-fx
 ::import-svg
 [(finalize [::import-svg "Import svg"])]
 (fn [{:keys [db]} [_ data]]
   (try (let [db (element.handlers/import-svg db data)] {:db db})
        (catch :default err {:dispatch [::app.events/toast-error err]}))))

(rf/reg-event-db
 ::animate
 [(finalize [::animate "Animate"])]
 (fn [db [_ attrs]]
   (element.handlers/animate db :animate attrs)))

(rf/reg-event-db
 ::animate-transform
 [(finalize [::animate-transform "Animate Transform"])]
 (fn [db [_ attrs]]
   (element.handlers/animate db :animateTransform attrs)))

(rf/reg-event-db
 ::animate-motion
 [(finalize [::animate-motion "Animate Motion"])]
 (fn [db [_ attrs]]
   (element.handlers/animate db :animateMotion attrs)))

(rf/reg-event-db
 ::add-mpath
 [(finalize [::add-motion-path "Add motion path"])]
 (fn [db _]
   (let [parent-els (element.handlers/filter-selected-by-tag db :animateMotion)]
     (reduce (fn [db parent]
               (element.handlers/create db {:type :element
                                            :tag :mpath
                                            :selected true
                                            :parent (:id parent)}))
             (element.handlers/deselect db)
             parent-els))))

(rf/reg-event-db
 ::set-easing
 [(finalize [::apply-easing "Apply easing"])]
 (fn [db [_ easing]]
   (element.handlers/set-easing db easing)))

(rf/reg-event-db
 ::set-parent
 [(finalize [::set-parent "Set parent"])]
 (fn [db [_ parent-id]]
   (element.handlers/set-parent db parent-id)))

(rf/reg-event-db
 ::move
 [(finalize [::move "Move"])]
 (fn [db [_ target-id position]]
   (element.handlers/move db target-id position)))

(rf/reg-event-db
 ::group
 [(finalize [::group "Group"])]
 (fn [db _]
   (element.handlers/group db)))

(rf/reg-event-db
 ::ungroup
 [(finalize [::ungroup "Ungroup"])]
 (fn [db _]
   (element.handlers/ungroup db)))

(rf/reg-event-db
 ::path-simplify
 [(finalize [::path-simplify "Simplify"])]
 (fn [db _]
   (element.handlers/manipulate-path db :simplify)))

(rf/reg-event-db
 ::path-smooth
 [(finalize [::path-smooth "Smooth"])]
 (fn [db _]
   (element.handlers/manipulate-path db :smooth)))

(rf/reg-event-db
 ::path-flatten
 [(finalize [::path-flatten "Flatten"])]
 (fn [db _]
   (element.handlers/manipulate-path db :flatten)))

(rf/reg-event-db
 ::path-reverse
 [(finalize [::path-reverse "Reverse"])]
 (fn [db _]
   (element.handlers/manipulate-path db :reverse)))

(rf/reg-event-fx
 ::copy
 (fn [{:keys [db]} _]
   (let [els (element.handlers/top-selected-sorted db)]
     (when (= (:state db) :idle)
       {:db (tool.handlers/deactivate db)
        :fx [(when (seq els)
               [::effects/clipboard-write
                {:data (element.handlers/clipboard-data db)
                 :on-error [::app.events/toast-error]}])]}))))

(rf/reg-event-fx
 ::cut
 [(finalize [::cut "Cut"])]
 (fn [{:keys [db]} _]
   (when (= (:state db) :idle)
     (let [els (element.handlers/top-selected-sorted db)]
       {:db (element.handlers/delete db)
        :fx [(when (seq els)
               [::effects/clipboard-write
                {:data (element.handlers/clipboard-data db)
                 :on-error [::app.events/toast-error]}])]}))))

(rf/reg-event-fx
 ::trace
 (fn [{:keys [db]} [_]]
   (let [images (element.handlers/filter-selected-by-tag db :image)]
     (when (= (:state db) :idle)
       {:db (tool.handlers/deactivate db)
        ::element.effects/trace {:data images
                                 :on-success [::create-traced-image]}}))))

(rf/reg-event-db
 ::create-traced-image
 [(finalize [::image-trace "Trace"])]
 (fn [db [_ data]]
   (element.handlers/import-svg db data)))

(rf/reg-event-fx
 ::import-file
 (fn [_ [_ ^js/FileSystemFileHandle file-handle ^js/File file position]]
   (when-let [file-type (.-type file)]
     (cond
       (= file-type "image/svg+xml")
       {::effects/file-read-as
        [file :text {"load" {:formatter (fn [data]
                                          {:svg data
                                           :label (.-name file)
                                           :position position})
                             :on-fire [::import-svg]}
                     "error" {:on-fire [::app.events/toast-error]}}]}

       (contains? config/image-mime-types file-type)
       {::element.effects/import-image
        {:file file
         :position position
         :on-success [::add]
         :on-error [::app.events/toast-error]}}

       :else
       (let [extension (last (string/split (.-name file) "."))]
         (when (= extension "rps")
           {:dispatch [::document.events/file-read nil file-handle file]}))))))

(rf/reg-event-db
 ::toggle-handle-selection
 [(finalize [::toggle-handle-selection "Toggle handle selection"])]
 (fn [db [_ el-id handle-id additive]]
   (element.handlers/toggle-handle-selection db el-id handle-id additive)))
