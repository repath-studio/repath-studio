(ns renderer.utils.transform
  (:require
   [clojure.math :as math]
   [clojure.string :as string]
   [malli.core :as m]
   [renderer.db :refer [TransformationMatrix TransformOperation Vec2]]
   [renderer.utils.cache :as cache]
   [renderer.utils.matrix :as utils.matrix]))

(def TransformOperations [:vector TransformOperation])

(defn ->number
  [s]
  (when-let [s (string/trim (or s ""))]
    (when (re-matches #"[+-]?([0-9]+([.][0-9]*)?|[.][0-9]+)([eE][+-]?[0-9]+)?$"
                      s)
      (js/parseFloat s))))

(defn tokenize
  [s]
  (vec (remove string/blank? (string/split (or s "") #"[,\s]+"))))

(defn ->type
  [s]
  (case (string/lower-case s)
    "translate" :translate
    "scale" :scale
    "rotate" :rotate
    "skewx" :skew-x
    "skewy" :skew-y
    "matrix" :matrix
    nil))

(defn parse-translate
  [args]
  (when (<= (count args) 2)
    (let [x (if (seq args) (->number (first args)) 0)
          y (if (>= (count args) 2) (->number (second args)) 0)]
      (when (and (number? x) (number? y))
        [:translate x y]))))

(defn parse-scale
  [args]
  (when (<= (count args) 2)
    (let [sx (if (seq args) (->number (first args)) 1)
          sy (if (>= (count args) 2) (->number (second args)) sx)]
      (when (and (number? sx) (number? sy))
        [:scale sx sy]))))

(defn parse-rotate
  [args]
  (case (count args)
    1 (let [a (->number (first args))]
        (when (number? a)
          [:rotate a 0 0]))
    3 (let [a (->number (nth args 0))
            cx (->number (nth args 1))
            cy (->number (nth args 2))]
        (when (and (number? a) (number? cx) (number? cy))
          [:rotate a cx cy]))
    nil))

(defn parse-skew
  [op-type args]
  (when (= (count args) 1)
    (let [a (->number (first args))]
      (when (number? a)
        [op-type a]))))

(defn parse-matrix
  [args]
  (when (= (count args) 6)
    (let [m (mapv ->number args)]
      (when (every? number? m)
        (vec (cons :matrix m))))))

(defn parse-op
  [op-type args]
  (case op-type
    :translate (parse-translate args)
    :scale (parse-scale args)
    :rotate (parse-rotate args)
    :skew-x (parse-skew :skew-x args)
    :skew-y (parse-skew :skew-y args)
    :matrix (parse-matrix args)
    nil))

(defn parse-ops
  [s]
  (when (and (string? s) (not (string/blank? s)))
    (let [matches (re-seq #"([a-zA-Z]+)(?:[(]([\s\S]*?)[)])?" s)
          ops (vec (map (fn [[_ op-type args]]
                          (parse-op (->type op-type) (tokenize args)))
                        matches))]
      (when (and (string/blank? (reduce (fn [acc [full]]
                                          (string/replace acc full ""))
                                        s
                                        matches))
                 (every? some? ops))
        ops))))

(def parse (cache/memoize-bounded parse-ops))

(defn op->matrix
  [[op-type & args]]
  (case op-type
    :translate (apply utils.matrix/translate args)
    :scale (utils.matrix/scale (vec args))
    :rotate (apply utils.matrix/rotate args)
    :skew-x (utils.matrix/skew-x (first args))
    :skew-y (utils.matrix/skew-y (first args))
    (vec args)))

(m/=> ops->matrix [:-> TransformOperations TransformationMatrix])
(defn ops->matrix
  [ops]
  (reduce (fn [acc op]
            (utils.matrix/compose acc (op->matrix op)))
          utils.matrix/identity-transform
          ops))

(defn snap
  [v]
  (cond
    (< (Math/abs v) utils.matrix/EPSILON) 0
    (< (Math/abs (dec v)) utils.matrix/EPSILON) 1
    :else v))

(defn close-matrix?
  [m1 m2]
  (every? (fn [[x1 x2]] (< (Math/abs (- x1 x2)) utils.matrix/EPSILON))
          (map vector m1 m2)))

(defn linear-decompose
  [[a b c d]]
  (let [det (- (* a d) (* b c))]
    (when (>= (Math/abs det) utils.matrix/EPSILON)
      (let [scale0 (Math/hypot a b)
            theta0 (Math/atan2 b a)
            flip-column? (and (neg? det) (neg? a))
            sx (if flip-column? (- scale0) scale0)
            theta1 (if flip-column? (+ theta0 Math/PI) theta0)
            theta (if (> theta1 Math/PI)
                    (- theta1 (* 2 Math/PI))
                    theta1)
            sy (/ det sx)
            v1 (+ c (* sy (Math/sin theta)))
            v2 (- d (* sy (Math/cos theta)))
            num (+ (* v1 (Math/cos theta)) (* v2 (Math/sin theta)))]
        {:sx sx
         :theta theta
         :sy sy
         :phi (Math/atan (/ num sx))}))))

(defn rotation-center
  [e f theta]
  (let [cos (Math/cos theta)
        sin (Math/sin theta)
        denom (* 2 (- 1 cos))]
    (when (>= (Math/abs denom) utils.matrix/EPSILON)
      [(/ (- (* e (- 1 cos)) (* f sin)) denom)
       (/ (+ (* e sin) (* f (- 1 cos))) denom)])))

(defn op-translate
  [e f]
  (when (or (not (zero? e)) (not (zero? f)))
    [:translate e f]))

(defn op-rotate
  [theta-deg]
  (when-not (zero? theta-deg)
    [:rotate theta-deg 0 0]))

(defn op-scale
  [sx sy]
  (when-not (and (zero? (dec sx)) (zero? (dec sy)))
    [:scale sx sy]))

(defn op-skew
  [phi-deg]
  (when-not (zero? phi-deg)
    [:skew-x phi-deg]))

(defn centered-rotate
  [m theta theta-deg]
  (let [e (nth m 4)
        f (nth m 5)
        c (rotation-center e f theta)
        c-ops (when c [[:rotate theta-deg (snap (first c)) (snap (second c))]])]
    (when (and c-ops (close-matrix? m (ops->matrix c-ops)))
      c-ops)))

(defn- build-ops
  [[a b c d e f] lin]
  (let [e (snap e)
        f (snap f)
        theta (:theta lin)
        theta-deg (snap (math/to-degrees theta))
        translate-op (op-translate e f)
        rotate-op (op-rotate theta-deg)
        scale-op (op-scale (snap (:sx lin)) (snap (:sy lin)))
        skew-op (op-skew (snap (math/to-degrees (:phi lin))))
        rotation-only? (and (not (zero? theta-deg))
                            (nil? scale-op)
                            (nil? skew-op))]
    (if rotation-only?
      (or (centered-rotate [a b c d e f] theta theta-deg)
          (vec (filter some? [translate-op rotate-op])))
      (vec (filter some? [translate-op rotate-op scale-op skew-op])))))

(m/=> matrix->ops [:-> TransformationMatrix TransformOperations])
(defn matrix->ops
  [[a b c d e f]]
  (if-let [lin (linear-decompose [a b c d])]
    (let [e (snap e)
          f (snap f)
          ops (build-ops [a b c d e f] lin)]
      (if (close-matrix? [a b c d e f] (ops->matrix ops))
        ops
        [[:matrix a b c d e f]]))
    [[:matrix a b c d e f]]))

(defn ->num
  [v]
  (js/parseFloat (.toFixed v 6)))

(defn op->string
  [[op-type & args]]
  (case op-type
    :translate
    (str "translate(" (->num (first args))
         (when (not (zero? (second args)))
           (str " " (->num (second args))))
         ")")

    :scale
    (if (zero? (- (first args) (second args)))
      (str "scale(" (->num (first args)) ")")
      (str "scale(" (->num (first args)) " " (->num (second args)) ")"))

    :rotate
    (str "rotate(" (->num (first args))
         (when (or (not (zero? (nth args 1)))
                   (not (zero? (nth args 2))))
           (str " " (->num (nth args 1)) " " (->num (nth args 2))))
         ")")

    :skew-x
    (str "skewX(" (->num (first args)) ")")

    :skew-y
    (str "skewY(" (->num (first args)) ")")

    (str (name op-type) "(" (string/join " " (map ->num args)) ")")))

(defn identity-op?
  [[op-type & args]]
  (let [args (mapv ->num args)]
    (case op-type
      (:rotate :skew-x :skew-y)
      (zero? (first args))

      :translate
      (every? zero? args)

      :scale
      (every? #(zero? (dec %)) args)

      :matrix
      (utils.matrix/identity? (vec args))

      false)))

(m/=> ops->string [:-> TransformOperations [:maybe string?]])
(defn ops->string
  [ops]
  (let [ops (vec (remove identity-op? ops))]
    (when (seq ops)
      (string/join " " (map op->string ops)))))

(m/=> compose-attr [:->
                    [:maybe string?] [:maybe TransformationMatrix]
                    [:maybe string?]])
(defn compose-attr
  [value op]
  (let [op (or op utils.matrix/identity-transform)
        m (utils.matrix/compose op (ops->matrix (or (parse value) [])))]
    (when-not (utils.matrix/identity? m)
      (ops->string (matrix->ops m)))))

(m/=> ->str [:-> TransformationMatrix [:maybe string?]])
(defn ->str
  [m]
  (ops->string (matrix->ops m)))

(m/=> unscale [:-> TransformationMatrix TransformationMatrix])
(defn unscale
  [m]
  (ops->matrix (vec (remove #(= :scale (first %)) (matrix->ops m)))))

(m/=> unscale-at [:-> TransformationMatrix Vec2 TransformationMatrix])
(defn unscale-at
  [m p]
  (let [u (unscale m)
        [a b c d _e _f] u
        [px py] p
        [qx qy] (utils.matrix/point m p)]
    [a b c d
     (- qx (+ (* a px) (* c py)))
     (- qy (+ (* b px) (* d py)))]))
