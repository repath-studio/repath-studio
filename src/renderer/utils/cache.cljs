(ns renderer.utils.cache
  (:require
   [malli.core :as m]))

(m/=> memoize-bounded [:-> ifn? ifn?])
(defn memoize-bounded
  [f]
  (let [cache (js/Map.)
        ;; Sized for a few hundred elements selection gesture.
        ;; Stays around 1MB per cache, at roughly 1KB per entry.
        parse-cache-limit 512]
    (fn [k]
      (if (.has cache k)
        (.get cache k)
        (let [v (f k)]
          (when (>= (.-size cache) parse-cache-limit)
            (.delete cache (first (.keys cache))))
          (.set cache k v)
          v)))))
