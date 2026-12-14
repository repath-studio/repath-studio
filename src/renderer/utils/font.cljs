(ns renderer.utils.font
  (:require
   ["opentype.js" :as opentype]
   [clojure.string :as string]
   [malli.core :as m]
   [renderer.app.db :refer [SystemFonts]]
   [renderer.db :refer [JS_Array JS_Object JS_Promise Vec2]]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.dom :as utils.dom]))

(m/=> font-data->path-data! [:-> JS_Object string? map? JS_Promise])
(defn font-data->path-data!
  [font-data text props]
  (let [{:keys [x y font-size]} props]
    (-> (.blob font-data)
        (.then (fn [^js/Blob blob]
                 (-> (.arrayBuffer blob)
                     (.then (fn [buffer]
                              (let [font (opentype/parse buffer)
                                    path (.getPath font text x y font-size)]
                                (.toPathData path #js {:flipY false}))))))))))

(m/=> font-data->lines-path-data! [:->
                                   JS_Object [:sequential string?] map?
                                   JS_Promise])
(defn font-data->lines-path-data!
  [font-data lines props]
  (let [{:keys [x y font-size line-height]} props]
    (-> (.blob font-data)
        (.then (fn [^js/Blob blob]
                 (-> (.arrayBuffer blob)
                     (.then (fn [buffer]
                              (let [font (opentype/parse buffer)]
                                (string/join
                                 (map-indexed
                                  (fn [i line]
                                    (.toPathData
                                     (.getPath font line x
                                               (+ y (* i line-height))
                                               font-size)
                                     #js {:flipY false}))
                                  lines)))))))))))

(m/=> includes-prop? [:-> string? string? boolean?])
(defn includes-prop?
  [v prop]
  (when v
    (string/includes? (string/lower-case v)
                      (string/lower-case prop))))

(m/=> match-font-by-weight [:->
                            string? [:sequential JS_Object]
                            [:sequential JS_Object]])
(defn match-font-by-weight
  [weight fonts]
  (let [weight-num (js/parseInt weight)
        weight-names (get utils.attribute/weight-name-mapping weight)
        includes-weight? (fn [font]
                           (->> weight-names
                                (some #(includes-prop? % (.-style font)))))
        weights (filter includes-weight? fonts)]
    (if (or (seq weights) (< weight-num 100))
      weights
      (recur (str (- weight-num 100)) fonts))))

(m/=> match-font [:-> JS_Array string? string? string? [:maybe JS_Object]])
(defn match-font
  [fonts family style weight]
  (let [families (filter #(includes-prop? family (.-family %)) fonts)
        styles (filter #(includes-prop? style (.-style %)) families)
        weights (match-font-by-weight weight (if (seq styles) styles families))]
    (or (first weights)
        (first styles)
        (first families)
        (first fonts))))

(m/=> default-font-path [:-> string? string? string?])
(defn default-font-path
  [font-style font-weight]
  (str "./css/files/noto-sans-latin-" font-weight
       "-"
       (if (= "normal" font-style) "normal" "italic") ; Oblique maps to italic.
       ".woff"))

(m/=> fetch-font-data [:-> [:maybe string?] string? string? JS_Promise])
(defn fetch-font-data
  "Returns a promise of font data for a local font matching family.
   Falls back to the bundled default font when no family is given."
  [family style weight]
  (if family
    (some-> (.-queryLocalFonts js/window)
            (.call)
            (.then #(match-font % family style weight)))
    (-> (default-font-path style weight)
        (js/fetch))))

(m/=> font-data->system-fonts [:-> JS_Array SystemFonts])
(defn font-data->system-fonts
  [available-fonts]
  (->> available-fonts
       (reduce (fn [fonts ^js/FontData font-data]
                 (let [family (.-family font-data)
                       style (.-style font-data)]
                   (assoc-in fonts [family style]
                             {:postscript-name (.-postscriptName font-data)
                              :full-name (.-fullName font-data)}))) {})))

(m/=> text-metrics [:-> [:maybe string?] number? [:maybe Vec2]])
(defn text-metrics
  [font-family font-size]
  (when-let [svg (utils.dom/get-canvas-element)]
    (let [text (.createElementNS js/document utils.dom/svg-ns "text")]
      (.setAttribute text "y" "100")
      (.setAttribute text "font-size" (str font-size))
      (.setAttribute text "font-family" (or font-family "var(--sans)"))
      (.appendChild text (.createTextNode js/document "Hgjpqy"))
      (.appendChild svg text)
      (let [bbox (.getBBox text)]
        (.remove text)
        [(- 100 (.-y bbox)) (.-height bbox)]))))
