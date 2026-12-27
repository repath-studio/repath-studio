(ns renderer.document.handlers
  (:require
   [clojure.string :as string]
   [config :as config]
   [malli.core :as m]
   [malli.transform :as m.transform]
   [renderer.app.db :refer [App]]
   [renderer.db :refer [Vec2]]
   [renderer.document.db
    :as document.db
    :refer [Document DocumentAttrs DocumentId DocumentTitle PersistedDocument
            RecentDocument HoveredId]]
   [renderer.document.migrations :as document.migrations]
   [renderer.element.db :refer [Element ElementId]]
   [renderer.element.handlers :as element.handlers]
   [renderer.frame.handlers :as frame.handlers]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.tool.db :refer [Handle HandleId]]
   [renderer.utils.bounds :as utils.bounds]
   [renderer.utils.compatibility :as utils.compatibility]
   [renderer.utils.dom :as utils.dom]
   [renderer.utils.element :as utils.element]
   [renderer.utils.vec :as utils.vec]))

(m/=> path [:function
            [:-> App vector?]
            [:-> App keyword? vector?]
            [:-> App keyword? [:* any?] vector?]])
(defn path
  ([db]
   [:documents (:active-document db)])
  ([db k]
   (conj (path db) k))
  ([db k & more]
   (apply conj (path db) k more)))

(m/=> entity [:-> App DocumentId Document])
(defn entity
  [db id]
  (get-in db [:documents id]))

(m/=> active [:-> App Document])
(defn active
  [db]
  (get-in db (path db)))

(m/=> set-active [:-> App DocumentId App])
(defn set-active
  [db id]
  (-> (assoc db :active-document id)
      (snap.handlers/rebuild-tree)))

(m/=> recent [:-> Document RecentDocument])
(defn recent
  [document]
  (m/decode RecentDocument
            document
            m.transform/strip-extra-keys-transformer))

(m/=> persisted [:-> App DocumentId PersistedDocument])
(defn persisted
  [db id]
  (-> PersistedDocument
      (m/decode (entity db id) m.transform/strip-extra-keys-transformer)
      (assoc :version (:version db))
      (update :elements (fn [elements]
                          (->> elements
                               (map (fn [[k v]]
                                      [k (utils.element/persisted v)]))
                               (into {}))))))

(m/=> close [:-> App DocumentId App])
(defn close
  [db id]
  (let [{:keys [active-document document-tabs]} db
        index (.indexOf document-tabs id)
        new-index (if (zero? index) (inc index) (dec index))
        active-id (if (= active-document id)
                    (get document-tabs new-index)
                    active-document)]
    (-> (if active-id
          (set-active db active-id)
          (dissoc db :active-document))
        (update :document-tabs #(filterv (complement #{id}) %))
        (update :documents dissoc id))))

(m/=> add-recent [:-> App map? App])
(defn add-recent
  [db document]
  (let [equals? (fn [x] (or (and (:path x)
                                 (= (:path x) (:path document)))
                            (= (:id x) (:id document))))]
    (cond-> db
      (or (:path document)
          (:file-handle document))
      (update :recent #(->> (recent document)
                            (conj (filterv (complement equals?) %))
                            (take-last config/max-recent-documents)
                            (vec))))))

(m/=> move-recent-to-front [:-> App DocumentId App])
(defn move-recent-to-front
  [db id]
  (let [recent-documents (:recent db)
        idx (.indexOf (map :id recent-documents) id)]
    (cond-> db
      (>= idx 0)
      (update :recent #(utils.vec/move % idx (dec (count recent-documents)))))))

(m/=> remove-recent [:-> App DocumentId App])
(defn remove-recent
  [db id]
  (update db :recent #(filterv (fn [x] (not= id (:id x))) %)))

(m/=> center [:-> App App])
(defn center
  [db]
  (cond-> db
    (and (:active-document db)
         (-> db :dom-rect))
    (-> (frame.handlers/focus)
        (snap.handlers/update-viewport-tree))))

(m/=> new-title [:-> App DocumentTitle])
(defn new-title
  [db]
  (let [documents (vals (:documents db))
        existing-titles (->> documents (map :title) set)]
    (loop [n 1]
      (let [title (str "Untitled-" n)]
        (if (contains? existing-titles title)
          (recur (inc n))
          title)))))

(m/=> create-tab [:-> App Document App])
(defn create-tab
  [db document]
  (let [{:keys [id title]} document
        {:keys [document-tabs active-document]} db
        active-index (.indexOf document-tabs active-document)
        document (cond-> document
                   (not title)
                   (assoc :title (new-title db)))]
    (-> db
        (assoc-in [:documents id] document)
        (set-active id)
        (update :document-tabs #(utils.vec/add % (inc active-index) id)))))

(m/=> create [:function
              [:-> App DocumentId App]
              [:-> App DocumentId [:maybe Vec2] App]])
(defn create
  ([db guid]
   (create db guid [595 842]))
  ([db guid size]
   (-> db
       (create-tab (assoc document.db/default :id guid))
       (element.handlers/create-default-canvas size)
       (center))))

(m/=> set-hovered-ids [:-> App [:set HoveredId] App])
(defn set-hovered-ids
  [db ids]
  (assoc-in db (path db :hovered-ids) ids))

(m/=> collapse-el [:-> App ElementId App])
(defn collapse-el
  [db id]
  (update-in db (path db :collapsed-ids) conj id))

(m/=> expand-el [:-> App ElementId App])
(defn expand-el
  [db id]
  (update-in db (path db :collapsed-ids) disj id))

(m/=> toggle-el-collapsed [:-> App ElementId App])
(defn toggle-el-collapsed
  [db id]
  (if (contains? (get-in db (path db :collapsed-ids)) id)
    (expand-el db id)
    (collapse-el db id)))

(m/=> attrs [:-> App DocumentAttrs])
(defn attrs
  [db]
  (-> db active :attrs))

(m/=> attr [:-> App keyword? any?])
(defn attr
  [db k]
  (get (attrs db) k))

(m/=> assoc-attr [:-> App keyword? any? App])
(defn assoc-attr
  [db k v]
  (cond-> db
    (:active-document db)
    (assoc-in (path db :attrs k) v)))

(m/=> update-attr [:-> App keyword? ifn? [:* any?] App])
(defn update-attr
  [db k f & args]
  (if (:active-document db)
    (apply update-in db (path db :attrs k) f args)
    db))

(m/=> update-saved-history-index [:function
                                  [:-> App App]
                                  [:-> App DocumentId App]])
(defn update-saved-history-index
  ([db]
   (update-saved-history-index db (:active-document db)))
  ([db id]
   (let [position (get-in db [:documents id :history :position])]
     (assoc-in db [:documents id :saved-history-index] position))))

(m/=> search-by-path [:-> App string? [:maybe DocumentId]])
(defn search-by-path
  [db document-path]
  (->> (:documents db)
       (vals)
       (some #(when (= document-path (:path %))
                (:id %)))))

(m/=> saved? [:function
              [:-> App boolean?]
              [:-> App DocumentId boolean?]])
(defn saved?
  ([db]
   (boolean (some->> (:active-document db) (saved? db))))
  ([db id]
   (let [document (get-in db [:documents id])
         history-position (get-in document [:history :position])]
     (= (:saved-history-index document) history-position))))

(m/=> open? [:-> App DocumentId boolean?])
(defn open?
  [db id]
  (->> (:document-tabs db)
       (some #{id})
       (boolean)))

(m/=> recent? [:-> App DocumentId boolean?])
(defn recent?
  [db id]
  (->> (:recent db)
       (some #(= id (:id %)))
       (boolean)))

(m/=> saved-ids [:-> App [:vector DocumentId]])
(defn saved-ids
  [db]
  (->> (:document-tabs db)
       (filterv (partial saved? db))))

(m/=> ->save-format [:-> PersistedDocument string?])
(defn ->save-format
  [document]
  (-> (apply dissoc document config/save-info-keys)
      (pr-str)))

(m/=> ->svg [:-> App string?])
(defn ->svg
  [db]
  (let [els (element.handlers/root-children db)]
    (if-not (and (= (count els) 1)
                 (utils.element/svg? (first els)))
      (utils.element/->svg els)
      (let [el (first els)
            [w h] (-> (utils.element/united-bbox els)
                      utils.bounds/->dimensions)]
        (utils.element/->string
         [(update el :attrs
                  #(cond-> (dissoc % :x :y :transform)
                     (not (:viewBox %))
                     (assoc :viewBox (string/join " " [0 0 w h]))

                     :always
                     (assoc :xmlns utils.dom/svg-ns
                            :width (str w)
                            :height (str h))))])))))

(m/=> ->print-html [:-> App string?])
(defn ->print-html
  [db]
  (let [[w h] (-> (element.handlers/root-children db)
                  (utils.element/united-bbox)
                  (utils.bounds/->dimensions))]
    (str "<!doctype html><html><head><style>"
         "@page { size: " w "pt " h "pt; margin: 0 } "
         "body { margin: 0 } "
         "body > svg { display: block; width: " w "pt; height: " h "pt }"
         "</style></head><body>" (->svg db) "</body></html>")))

(m/=> migrate [:-> map? map?])
(defn migrate
  [document]
  (utils.compatibility/migrate document document.migrations/migrations))

(m/=> recently-closed [:-> App [:vector RecentDocument]])
(defn recently-closed
  [db]
  (->> (:recent db)
       (filter #(not (open? db (:id %))))
       (reverse)))

(m/=> hover [:-> App [:or Element Handle] App])
(defn hover
  [db el]
  (update-in db (path db :hovered-ids) conj
             (if (= (:type el) :handle)
               [(:parent el) (:id el)]
               (:id el))))

(m/=> ignore [:-> App [:or ElementId HandleId] App])
(defn ignore
  [db id]
  (cond-> db
    (and (:active-document db) id)
    (update-in (path db :ignored-ids) conj id)))

(m/=> clear-hovered [:-> App App])
(defn clear-hovered
  [db]
  (cond-> db
    (:active-document db)
    (assoc-in (path db :hovered-ids) #{})))

(m/=> clear-ignored [:-> App App])
(defn clear-ignored
  [db]
  (cond-> db
    (:active-document db)
    (assoc-in (path db :ignored-ids) #{})))
