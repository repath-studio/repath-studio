(ns renderer.utils.easing
  "Easing functions applied as SMIL attribute presets."
  (:require
   [clojure.string :as string]
   [malli.core :as m]
   [renderer.utils.attribute :as utils.attribute]))

(def spline-presets
  {:ease [0.25 0.1 0.25 1]
   :ease-in-quad [0.11 0 0.5 0]
   :ease-out-quad [0.5 1 0.89 1]
   :ease-in-out-quad [0.645 0.045 0.355 1]
   :ease-in-cubic [0.32 0 0.67 0]
   :ease-out-cubic [0.33 1 0.68 1]
   :ease-in-out-cubic [0.65 0 0.35 1]
   :ease-in-sine [0.12 0 0.39 0]
   :ease-out-sine [0.61 1 0.88 1]
   :ease-in-out-sine [0.37 0 0.63 1]})

(def EasingFunction
  (into [:enum :linear] (keys spline-presets)))

(m/=> values-count [:-> [:maybe string?] pos-int?])
(defn values-count
  [values]
  (max 2 (->> (string/split (or values "") #";")
              (remove string/blank?)
              (count))))

(m/=> ->even-spaced [:-> pos-int? string?])
(defn ->even-spaced
  "Evenly spaced fractions from 0 to 1."
  [n]
  (string/join ";" (map #(utils.attribute/->fixed (/ % (dec n))) (range n))))

(m/=> ->key-splines [:-> EasingFunction pos-int? string?])
(defn ->key-splines
  "The easing's Bézier control points, repeated once per interpolation interval.
   https://developer.mozilla.org/en-US/docs/Web/SVG/Reference/Attribute/keySplines"
  [easing n]
  (->> (spline-presets easing)
       (map utils.attribute/->fixed)
       (string/join " ")
       (repeat (dec n))
       (string/join ";")))
