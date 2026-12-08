(ns renderer.app.migrations
  (:require
   [clojure.set :as set]))

(def migrations
  [[[0 4 23] (fn [app]
               (-> app
                   (update :snap dissoc :transient-active :threshold)
                   (update :panels set/rename-keys
                           {:repl-history :shell-output})))]
   [[0 4 30] (fn [app]
               (update-in app [:snap :options] set/union
                          #{:alignment :grid :guides}))]
   [[0 4 32] (fn [app]
               (update-in app [:snap :options] set/union #{:centroids}))]])
