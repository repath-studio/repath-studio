(ns renderer.app.events
  (:require
   [cognitect.transit :as transit]
   [config :as config]
   [re-frame.core :as rf]
   [renderer.action.effects :as-alias action.effects]
   [renderer.action.handlers :as action.handlers]
   [renderer.app.db :as app.db]
   [renderer.app.effects :as-alias app.effects]
   [renderer.app.events :as-alias app.events]
   [renderer.app.handlers :as app.handlers]
   [renderer.dialog.events :as-alias dialog.events]
   [renderer.document.events :as-alias document.events]
   [renderer.document.handlers :as document.handlers]
   [renderer.effects :as-alias effects]
   [renderer.error.events :as-alias error.events]
   [renderer.i18n.effects :as-alias i18n.effects]
   [renderer.i18n.events :as-alias i18n.events]
   [renderer.i18n.handlers :as i18n.handlers]
   [renderer.input.events :as-alias input.events]
   [renderer.input.impl.keyboard :as impl.keyboard]
   [renderer.shell.events :as-alias shell.events]
   [renderer.snap.handlers :as snap.handlers]
   [renderer.theme.effects :as-alias theme.effects]
   [renderer.theme.events :as-alias theme.events]
   [renderer.utils.font :as utils.font]
   [renderer.window.events :as-alias window.events]))

(def persist
  (rf/->interceptor
   :id ::persist
   :after (fn [context]
            (let [db (rf/get-effect context :db)
                  fx (rf/get-effect context :fx)]
              (cond-> context
                db
                (rf/assoc-effect :fx (conj (or fx [])
                                           [::app.effects/persist])))))))

(def ipc-listeners
  (->> [["maximized" [::window.events/set-maximized true]]
        ["unmaximized" [::window.events/set-maximized false]]
        ["entered-fullscreen" [::window.events/set-fullscreen true]]
        ["leaved-fullscreen" [::window.events/set-fullscreen false]]
        ["minimized" [::window.events/set-minimized true]]
        ["restored" [::window.events/set-minimized false]]
        ["focused" [::window.events/set-focused true]]
        ["blurred" [::window.events/set-focused false]]
        ["update-available" [::update-available]]
        ["document-opened-from-args" [::document.events/load-from-args]]]
       (mapv (partial vector ::effects/ipc-on))))

(defn- json->clj
  [data]
  (let [reader (transit/reader :json)]
    (try (transit/read reader data)
         (catch :default err
           (rf/dispatch [::app.events/toast-error err])))))

(rf/reg-event-fx
 ::initialize
 [(rf/inject-cofx ::app.effects/user-agent)
  (rf/inject-cofx ::app.effects/platform)
  (rf/inject-cofx ::app.effects/web-platform)
  (rf/inject-cofx ::app.effects/versions)
  (rf/inject-cofx ::app.effects/standalone)
  (rf/inject-cofx ::app.effects/features)
  (rf/inject-cofx ::i18n.effects/language)]
 (fn [{:keys [user-agent platform web-platform versions standalone features
              language]} _]
   {:db (assoc app.db/default
               :platform platform
               :web-platform web-platform
               :versions versions
               :standalone standalone
               :user-agent user-agent
               :features features
               :system-lang language)
    :fx (into [[::app.effects/get-local-store
                {:store-key config/app-name
                 :formatter json->clj
                 :on-success [::load-local-db]
                 :on-error [::app.events/toast-error]
                 :on-finally [::db-loaded]}]]
              ipc-listeners)}))

(rf/reg-event-fx
 ::load-local-db
 (fn [{:keys [db]} [_ persisted-db]]
   (let [app-db (-> (merge db persisted-db)
                    (app.handlers/migrate)
                    (update :documents update-vals
                            (fn [document]
                              (-> document
                                  (assoc :version (:version persisted-db))
                                  (document.handlers/migrate)))))]
     (if (app.db/valid? app-db)
       {:db app-db}
       {::app.effects/clear-local-store
        {:on-success [::app.events/toast
                      :error
                      (i18n.handlers/t db [::invalid-configuration
                                           "Invalid configuration"])
                      {:description
                       (i18n.handlers/t db [::configuration-reset
                                            "Your configuration was invalid and
                                             has been reset."])}]}}))))

(rf/reg-event-db
 ::set-loading
 (fn [db [_ state]]
   (assoc db :loading state)))

(rf/reg-event-db
 ::set-install-prompt
 (fn [db [_ prompt]]
   (assoc db :install-prompt prompt)))

(rf/reg-event-fx
 ::install
 (fn [{:keys [db]} _]
   (when-let [install-prompt (:install-prompt db)]
     {::app.effects/install
      {:prompt install-prompt
       :outcomes {"dismissed" nil
                  "accepted" [::set-install-prompt nil]}}})))

(def listeners
  (->> [[js/document "keydown" [::input.events/keyboard] impl.keyboard/->clj]
        [js/document "keyup" [::input.events/keyboard] impl.keyboard/->clj]
        [js/document "fullscreenchange" [::window.events/update-fullscreen]]
        [js/window "focus" [::window.events/update-focused]]
        [js/window "blur" [::window.events/update-focused]]
        [js/window "resize" [::window.events/update-width]]
        [js/window "beforeinstallprompt" [::set-install-prompt]]]
       (mapv (partial vector ::effects/add-event-listener))))

(rf/reg-event-fx
 ::db-loaded
 (fn [{:keys [db]} _]
   {:db (cond-> db
          (:active-document db)
          (snap.handlers/rebuild-tree))
    :fx (into [;; The order of the following events is important.
               ;; Changes require thorough testing on all platforms.
               [:dispatch [::error.events/init-reporting]]
               [:dispatch [::theme.events/set-native-mode]]
               [:dispatch [::theme.events/update-data-theme]]
               [:dispatch [::theme.events/update-meta-color]]
               [:dispatch [::window.events/update-width]]
               [:dispatch [::i18n.events/set-lang-attrs]]
               [:dispatch [::shell.events/init]]
               [:dispatch [::document.events/open-from-args]]
               ;; We initialize values that might flicker the view before this
               ;; and flush to render once so we can get the canvas size.
               [:dispatch ^:flush-dom [::set-loading false]]
               [::app.effects/hide-splash-screen]
               [::effects/ipc-send ["initialized"]]
               [::theme.effects/add-listener [::theme.events/set-native-mode]]
               [::app.effects/setup-paper]
               ;; The status bar needs to be updated later for some reason.
               [:dispatch [::theme.events/update-mobile-status-bar]]
               [::action.effects/update-keydown-rules
                (action.handlers/actions-with-shortcuts db)]]
              listeners)}))

(rf/reg-event-db
 ::set-system-fonts
 (fn [db [_ fonts]]
   (assoc db :system-fonts fonts)))

(rf/reg-event-db
 ::toggle-debug-info
 [persist]
 (fn [db [_]]
   (update db :debug-info not)))

(rf/reg-event-db
 ::toggle-help-bar
 [persist]
 (fn [db [_]]
   (update db :help-bar not)))

(rf/reg-event-db
 ::toggle-auto-update
 [persist]
 (fn [db [_]]
   (update db :auto-update not)))

(rf/reg-event-fx
 ::update-available
 (fn [{:keys [db]} [_ version]]
   (cond-> {:db (assoc db :pending-update version)}
     (:auto-update db)
     (assoc :dispatch [::dialog.events/show-update version]))))

(rf/reg-event-fx
 ::apply-update
 (fn [{:keys [db]} _]
   {:db (dissoc db :pending-update)
    ::effects/ipc-invoke
    {:channel "apply-update"
     :on-error [::app.events/toast-error]
     :on-success [::app.events/toast
                  :success
                  (i18n.handlers/t db [::download-complete "Download complete"])
                  {:description
                   (i18n.handlers/t db [::restart-to-update
                                        "The app will be updated when it is
                                         restarted."])}]}}))

(rf/reg-event-db
 ::set-backdrop
 (fn [db [_ visible]]
   (assoc db :backdrop visible)))

(rf/reg-event-fx
 ::load-system-fonts
 (fn [_ _]
   {::app.effects/query-local-fonts
    {:on-success [::set-system-fonts]
     :on-error [::app.events/toast-error]
     :formatter utils.font/font-data->system-fonts}}))

(def schema-validator
  (rf/->interceptor
   :id ::schema-validator
   :after (fn [context]
            (let [db (or (rf/get-effect context :db)
                         (rf/get-coeffect context :db))
                  fx (rf/get-effect context :fx)
                  event (rf/get-coeffect context :event)]
              (cond-> context
                db
                (rf/assoc-effect :fx (conj (or fx []) [::app.effects/validate
                                                       [db event]])))))))

(rf/reg-event-fx
 ::toast
 (fn [_ [_ toast-type title options]]
   {::app.effects/toast [toast-type title options]}))

(rf/reg-event-fx
 ::toast-error
 (fn [_ [_ ^js/Error error]]
   {::app.effects/toast [:error
                         (.-name error)
                         {:description (or (.-message error)
                                           (str error))}]}))

(rf/reg-global-interceptor
 (rf/->interceptor
  :id ::enqueue-fx
  :after (fn [context]
           (let [db (rf/get-effect context :db)
                 fx (rf/get-effect context :fx)]
             (cond-> context
               db
               (-> (rf/assoc-effect :fx (apply conj (or fx []) (:fx db)))
                   (rf/assoc-effect :db (assoc db :fx []))))))))
