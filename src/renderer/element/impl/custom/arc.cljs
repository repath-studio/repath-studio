(ns renderer.element.impl.custom.arc
  "A segment of an ellipse, rendered as an SVG <path>."
  (:require
   ["svg-path-bbox" :refer [svgPathBbox]]
   ["svgpath" :as svgpath]
   [clojure.math :as math]
   [clojure.string :as string]
   [re-frame.core :as rf]
   [renderer.attribute.hierarchy :as attribute.hierarchy]
   [renderer.attribute.impl.angle :as-alias attribute.impl.angle]
   [renderer.attribute.views :as attribute.views]
   [renderer.element.hierarchy :as element.hierarchy]
   [renderer.element.subs :as-alias element.subs]
   [renderer.hierarchy :as hierarchy]
   [renderer.input.impl.pointer :as input.impl.pointer]
   [renderer.utils.attribute :as utils.attribute]
   [renderer.utils.length :as utils.length]
   [renderer.utils.math :as utils.math]
   [renderer.utils.path :as utils.path]
   [renderer.utils.svg :as utils.svg]
   [renderer.utils.transform :as utils.transform]))

(hierarchy/derive! :arc ::element.hierarchy/custom)

(hierarchy/derive! :arc/start ::attribute.impl.angle/angle)
(hierarchy/derive! :arc/end ::attribute.impl.angle/angle)

(defn start-angle
  [el]
  (or (-> el :attrs :arc/start utils.transform/->number) 15))

(defn end-angle
  [el]
  (or (-> el :attrs :arc/end utils.transform/->number) 255))

(defn arc-sweep
  [el]
  (mod (- (end-angle el) (start-angle el)) 360))

(defn point
  [[cx cy rx ry] angle]
  [(+ cx (utils.math/angle-dx angle rx))
   (+ cy (utils.math/angle-dy angle ry))])

(defn- arc-params
  [el]
  (let [{{:keys [cx cy rx ry]} :attrs} el]
    (mapv utils.length/unit->px [cx cy rx ry])))

(defn complement-path
  [el]
  (when (pos? (arc-sweep el))
    (let [[_ _ rx ry :as params] (arc-params el)
          end (end-angle el)
          sweep (- 360 (arc-sweep el))
          p (fn [angle]
              (->> (point params angle)
                   (map utils.attribute/->fixed)
                   (string/join ",")))]
      (str "M" (p end)
           " A" rx "," ry " 0 "
           (if (> sweep 180) 1 0) ",1 "
           (p (+ end sweep))))))

(defn shape
  [el]
  (or (-> el :attrs :arc/shape) "open"))

(defmethod attribute.hierarchy/description [:arc :cx]
  []
  [::cx "Horizontal coordinate of the arc's center."])

(defmethod attribute.hierarchy/description [:arc :cy]
  []
  [::cy "Vertical coordinate of the arc's center."])

(defmethod attribute.hierarchy/description [:arc :rx]
  []
  [::rx "Horizontal radius of the arc."])

(defmethod attribute.hierarchy/description [:arc :ry]
  []
  [::ry "Vertical radius of the arc."])

(defmethod attribute.hierarchy/description [:arc :arc/start]
  []
  [::start "Angle where the arc starts, in degrees."])

(defmethod attribute.hierarchy/description [:arc :arc/end]
  []
  [::end "Angle where the arc ends, in degrees."])

(defmethod attribute.hierarchy/initial [:arc :arc/start]
  []
  "15")

(defmethod attribute.hierarchy/initial [:arc :arc/end]
  []
  "255")

(defmethod attribute.hierarchy/description [:arc :arc/shape]
  []
  [::shape "Whether and how the arc's path is closed: open, closed by a chord
            between its endpoints, or closed with two radii to the center."])

(defmethod attribute.hierarchy/initial [:arc :arc/shape]
  []
  "open")

(defmethod attribute.hierarchy/form-element [:arc :arc/shape]
  [_ k v attrs]
  [attribute.views/select-input k v
   (merge attrs
          {:default-value "open"
           :items [{:key :open
                    :value "open"
                    :label [::shape-open "Open"]
                    :icon "arc-shape-open"}
                   {:key :closed
                    :value "closed"
                    :label [::shape-closed "Closed"]
                    :icon "arc-shape-closed"}
                   {:key :radii
                    :value "radii"
                    :label [::shape-closed-with-radii "Closed with two radii"]
                    :icon "arc-shape-radii"}]})])

(defmethod element.hierarchy/properties :arc
  []
  {:icon "arc"
   :label [::label "Arc"]
   :description [::description
                 "A segment of an ellipse, rendered as a <path>. The shape is
                  defined by its center, a radius per axis, and the start and
                  end angles of the sweep."]
   :ratio-locked true
   :attrs [:arc/shape
           :cx
           :cy
           :rx
           :ry
           :arc/start
           :arc/end
           :fill
           :stroke
           :stroke-width
           :stroke-linecap
           :stroke-linejoin
           :stroke-dasharray
           :opacity
           :id
           :class]})

(defmethod element.hierarchy/render :arc
  [el]
  (let [pointer-handler (partial input.impl.pointer/handler! el)]
    [:path (merge {:d (element.hierarchy/path el)
                   :on-pointer-up pointer-handler
                   :on-pointer-down pointer-handler
                   :on-pointer-move pointer-handler}
                  (select-keys (:attrs el) [:transform
                                            :stroke
                                            :fill
                                            :stroke-width
                                            :stroke-linecap
                                            :stroke-linejoin
                                            :stroke-dasharray
                                            :opacity
                                            :id
                                            :class]))]))

(defmethod element.hierarchy/path :arc
  [el]
  (let [[cx cy rx ry :as params] (arc-params el)
        start (start-angle el)
        sweep (arc-sweep el)
        p (fn [angle]
            (->> (point params angle)
                 (map utils.attribute/->fixed)
                 (string/join ",")))
        command (fn [angle sweep-angle]
                  (str "A" rx "," ry " 0 "
                       (if (> sweep-angle 180) 1 0) ",1 "
                       (p (+ angle sweep-angle))))
        arc (if (zero? sweep)
              (str (command start 180) " " (command start 360))
              (command start sweep))
        center (->> [cx cy]
                    (map utils.attribute/->fixed)
                    (string/join ","))]
    (-> (case (shape el)
          "radii" (str "M" center " L" (p start) " " arc " Z")
          "closed" (str "M" (p start) " " arc " Z")
          (str "M" (p start) " " arc))
        (utils.path/manipulate nil))))

(defmethod element.hierarchy/bbox :arc
  [el transform]
  (some-> (element.hierarchy/path el)
          (svgpath)
          (.matrix (clj->js transform))
          (.toString)
          (svgPathBbox)
          (vec)))

(defmethod element.hierarchy/centroid :arc
  [el]
  (let [{{:keys [cx cy]} :attrs} el]
    (mapv utils.length/unit->px [cx cy])))

(defmethod element.hierarchy/area :arc
  [el]
  (let [[_ _ rx ry] (arc-params el)
        sweep (arc-sweep el)
        sweep (if (zero? sweep) 360 sweep)]
    (* Math/PI rx ry (/ sweep 360))))

(defmethod element.hierarchy/handles :arc
  [el]
  (let [[cx cy rx ry :as params] (arc-params el)]
    [{:type :handle
      :action :edit
      :rounded true
      :label [::start-handle "start angle handle"]
      :parent (:id el)
      :position (point params (start-angle el))
      :id :arc/start}
     {:type :handle
      :action :edit
      :rounded true
      :label [::end-handle "end angle handle"]
      :parent (:id el)
      :position (point params (end-angle el))
      :id :arc/end}
     {:type :handle
      :action :edit
      :label [::rx-handle "x radius handle"]
      :parent (:id el)
      :position [(+ cx rx) cy]
      :id :rx}
     {:type :handle
      :action :edit
      :label [::ry-handle "y radius handle"]
      :parent (:id el)
      :position [cx (- cy ry)]
      :id :ry}]))

(defn drag-angle
  [[_ _ rx ry] center position lock?]
  (let [angle (cond-> (utils.math/angle center position)
                lock?
                utils.math/snap-angle)
        radians (math/to-radians angle)]
    (-> (Math/atan2 (* (Math/sin radians) rx)
                    (* (Math/cos radians) ry))
        (math/to-degrees)
        (mod 360)
        (utils.attribute/->fixed))))

(defmethod element.hierarchy/handle-drag :arc
  [el [x y] handle lock?]
  (let [params (arc-params el)
        center (subvec params 0 2)]
    (case handle
      :arc/start
      (attribute.hierarchy/update-attr
       el :arc/start
       (constantly
        (drag-angle params center
                    (utils.math/v-add (point params (start-angle el)) [x y])
                    lock?)))

      :arc/end
      (attribute.hierarchy/update-attr
       el :arc/end
       (constantly
        (let [angle (drag-angle
                     params center
                     (utils.math/v-add (point params (end-angle el)) [x y])
                     lock?)]
          (cond-> angle (= (start-angle el) angle) (- 0.001)))))

      :rx
      (attribute.hierarchy/update-attr el :rx
                                       #(-> % utils.length/unit->px
                                            (+ x) (abs)
                                            (utils.attribute/->fixed)))

      :ry
      (attribute.hierarchy/update-attr el :ry
                                       #(-> % utils.length/unit->px
                                            (- y) (abs)
                                            (utils.attribute/->fixed)))

      el)))

(defmethod element.hierarchy/render-edit :arc
  [el]
  (let [transform @(rf/subscribe [::element.subs/transform (:id el)])
        [cx cy rx ry] (arc-params el)
        wpoint (partial utils.transform/point transform)
        center (wpoint [cx cy])
        edge-x (wpoint [(+ cx rx) cy])
        edge-y (wpoint [cx (- cy ry)])
        [rx-label-x rx-label-y] (wpoint [(+ cx (/ rx 2)) cy])
        [ry-label-x ry-label-y] (wpoint [cx (- cy (/ ry 2))])
        invisible-d (some-> (complement-path el)
                            (svgpath)
                            (.matrix (clj->js transform))
                            (.toString))]
    [:<>
     [utils.svg/times center]
     [utils.svg/line center edge-x :stroke "var(--accent-foreground)"]
     [utils.svg/line center edge-y :stroke "var(--accent-foreground)"]
     [utils.svg/line center edge-x :stroke-dasharray 5]
     [utils.svg/line center edge-y :stroke-dasharray 5]

     (when invisible-d
       [utils.svg/dashed-path invisible-d {}])

     [utils.svg/label (utils.attribute/->fixed rx 2 false) {:x rx-label-x
                                                            :y rx-label-y}]

     [utils.svg/label (utils.attribute/->fixed ry 2 false) {:x ry-label-x
                                                            :y ry-label-y}]]))

(defmethod element.hierarchy/snapping-points :arc
  [el]
  (let [params (arc-params el)]
    (mapv #(with-meta % {:label [::endpoint "endpoint"]})
          [(point params (start-angle el))
           (point params (end-angle el))])))

(defn transform-radii
  [el matrix]
  (let [[a b c d _e _f] matrix
        swapped? (utils.transform/antidiagonal? matrix)
        {:keys [cx cy rx ry stroke-width]} (:attrs el)
        [cx cy rx ry] (mapv utils.length/unit->px [cx cy rx ry])
        [cx cy] (utils.transform/point matrix [cx cy])
        padding (/ (utils.length/unit->px stroke-width) 2)
        update-size (fn [ratio size]
                      (- (* (+ size padding) (abs ratio)) padding))
        [rx-ratio ry-ratio] (if swapped? [c b] [a d])
        [rx-src ry-src] (if swapped? [ry rx] [rx ry])]
    (-> el
        (attribute.hierarchy/update-attr :cx (constantly cx))
        (attribute.hierarchy/update-attr :cy (constantly cy))
        (attribute.hierarchy/update-attr
         :rx (constantly (update-size rx-ratio rx-src)))
        (attribute.hierarchy/update-attr
         :ry (constantly (update-size ry-ratio ry-src))))))

(defn transform-angles
  [el old-params matrix]
  (let [params (arc-params el)
        center (subvec params 0 2)
        angle (fn [deg]
                (drag-angle params center
                            (utils.transform/point matrix
                                                   (point old-params deg))
                            false))
        mirror? (neg? (utils.transform/determinant matrix))
        start' (angle (start-angle el))
        end' (angle (end-angle el))]
    (-> el
        (attribute.hierarchy/update-attr
         :arc/start (constantly (if mirror? end' start')))
        (attribute.hierarchy/update-attr
         :arc/end (constantly (if mirror? start' end'))))))

(defmethod element.hierarchy/transform :arc
  [el matrix]
  (if-not (or (utils.transform/axis-aligned? matrix)
              (utils.transform/antidiagonal? matrix))
    (attribute.hierarchy/update-attr el :transform matrix)
    (let [old-params (arc-params el)
          el (transform-radii el matrix)]
      (cond-> el
        (pos? (arc-sweep el))
        (transform-angles old-params matrix)))))
