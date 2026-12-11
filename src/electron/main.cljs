(ns electron.main
  "https://www.electronjs.org/docs/latest/tutorial/process-model#the-main-process"
  (:require
   ["@electron/devtron" :refer [devtron]]
   ["@sentry/electron/main" :as sentry-electron-main]
   ["electron" :refer [app shell ipcMain BrowserWindow Menu]]
   ["electron-log/main" :as log]
   ["electron-updater" :refer [autoUpdater]]
   ["os" :as os]
   ["path" :as path]
   ["url" :as url]
   [config :as config]
   [electron.file :as file]))

(defonce main-window (atom nil))
(defonce loading-window (atom nil))

(defn send-to-renderer
  ([channel]
   (send-to-renderer channel nil))
  ([channel data]
   (.send (.-webContents ^js @main-window) channel (clj->js data))))

(def context-menu
  (.buildFromTemplate Menu #js [#js {:role "copy"}
                                #js {:role "cut"}
                                #js {:role "paste"}
                                #js {:role "selectall"}]))

(def allowed-urls
  #{"repath.studio"
    "github.com"
    "w3c.github.io"
    "w3.org"
    "developer.mozilla.org"
    "svgwg.org"
    "fxtf.org"
    "drafts.fxtf.org"
    "csswg.org"
    "drafts.csswg.org"
    "blobs.dev"})

(defn allowed-url?
  [^js/Url url]
  (and (= (.-protocol url) "https:")
       (contains? allowed-urls (.-host url))))

(defn open-external
  [url]
  (when-let [url-parsed (try (js/URL. url)
                             (catch :default _err nil))]
    (when (allowed-url? url-parsed)
      (.openExternal shell url-parsed.href))))

(defn open-arg-document
  [argv]
  (when (and (> (count argv) 1)
             (file/existing-file? (last argv)))
    (file/open (last argv))))

(defn on-initialized
  []
  (.show ^js @main-window)
  (.close ^js @loading-window)
  (.initialize log)

  (set! (.-autoDownload autoUpdater) false)

  (.on autoUpdater "update-available"
       (fn [^js info]
         (send-to-renderer "update-available" (.-version info))))

  (.checkForUpdatesAndNotify autoUpdater)

  (send-to-renderer (if (.isMaximized ^js @main-window)
                      "maximized"
                      "unmaximized"))
  (send-to-renderer (if (.isFullScreen ^js @main-window)
                      "entered-fullscreen"
                      "leaved-fullscreen")))

(defn register-ipc-on-events []
  (doseq
   [[e f]
    [["initialized" on-initialized]
     ["relaunch" #(doto app (.relaunch) (.exit))]
     ["open-remote-url" open-external]
     ["open-directory" #(.showItemInFolder shell %)]
     ["minimize" #(.minimize ^js @main-window)]
     ["toggle-fullscreen" #(let [v (.isFullScreen ^js @main-window)]
                             (.setFullScreen ^js @main-window (not v)))]
     ["toggle-maximized" #(if (.isMaximized ^js @main-window)
                            (.unmaximize ^js @main-window)
                            (.maximize ^js @main-window))]
     ["toggle-devtools" #(if (.isDevToolsOpened ^js @main-window)
                           (.closeDevTools ^js @main-window)
                           (.openDevTools ^js @main-window))]]]
    (.on ipcMain e #(f %2))))

(defn register-ipc-handle-events []
  (doseq
   [[e f]
    [["open-documents" file/open]
     ["save-document" file/save]
     ["save-document-as" file/save-as]
     ["print" file/show-print-dialog]
     ["open-documents-from-args" #(open-arg-document (.-argv js/process))]
     ["apply-update" #(.downloadUpdate autoUpdater)]]]
    (.handle ipcMain e #(f %2))))

(defn register-window-events []
  (doseq
   [[window-event renderer-event]
    [["maximize" "maximized"]
     ["unmaximize" "unmaximized"]
     ["enter-full-screen" "entered-fullscreen"]
     ["leave-full-screen" "leaved-fullscreen"]
     ["minimize" "minimized"]
     ["restore" "restored"]
     ["focus" "focused"]
     ["blur" "blurred"]]]
    (.on ^js @main-window window-event #(send-to-renderer renderer-event))))

(defn register-web-contents-events []
  (let [web-contents (.-webContents ^js @main-window)]
    (doseq
     [[web-contents-event f]
      [["will-frame-navigate" #(.preventDefault %)]
       ["closed" #(reset! main-window nil)]
       ["context-menu" (fn [_e ^js params]
                         (when (or (.-isEditable params)
                                   (seq (.-selectionText params)))
                           (.popup ^js context-menu)))]]]
      (.on web-contents web-contents-event f))))

(defn set-window-open-handler []
  (.setWindowOpenHandler (.-webContents ^js @main-window)
                         (fn [details]
                           (open-external (.-url details))
                           #js {:action "deny"})))

(defn resource-path
  [s]
  (url/format #js {:pathname (.join path js/__dirname s)
                   :protocol "file"}))

(defn init-main-window!
  []
  (reset! main-window
          (BrowserWindow.
           #js {:name "main-window"
                :width 1920
                :height 1080
                :titleBarStyle (when (= (.platform os) "darwin") "hidden")
                :trafficLightPosition #js {:x 8
                                           :y 10}
                :icon (resource-path "/public/img/icon.png")
                :frame false
                :show false
                :windowStatePersistence true
                :transparent true
                :webPreferences
                #js {:sandbox false
                     :preload (.join path js/__dirname "preload.js")}}))

  (when config/debug?
    (.install devtron))

  (set-window-open-handler)

  (.loadURL ^js @main-window (if config/debug?
                               "http://localhost:8080"
                               (resource-path "/public/index.html")))

  (register-web-contents-events)
  (register-ipc-on-events)
  (register-ipc-handle-events)
  (register-window-events))

(defn init-loading-window! []
  (reset! loading-window
          (BrowserWindow.
           #js {:width 720
                :height 576
                :icon (resource-path "/public/img/icon.png")
                :show false
                :alwaysOnTop true
                :transparent true
                :frame false}))
  (.once ^js @loading-window "show" init-main-window!)
  (.loadURL ^js @loading-window (resource-path "/public/loading.html"))
  (.once ^js (.-webContents @loading-window)
         "did-finish-load"
         #(.show ^js @loading-window)))

(defn on-second-instance
  [argv]
  (when (.isMinimized ^js @main-window)
    (.restore @main-window))
  (.focus @main-window)
  (some->> (open-arg-document argv)
           (send-to-renderer
            "document-opened-from-args")))

(defn ^:export init! []
  (if (.requestSingleInstanceLock app)
    (do (sentry-electron-main/init config/sentry)
        (.on app "window-all-closed" #(when-not (= js/process.platform "darwin")
                                        (.quit app)))
        (.on app "ready" init-loading-window!)
        (.on app "second-instance" (fn [_event argv _cwd]
                                     (when @main-window
                                       (on-second-instance argv)))))
    (.quit app)))
