(ns renderer.utils.matrix
  (:require
   [clojure.math :as math]
   [malli.core :as m]
   [renderer.db :refer [BBox TransformationMatrix Vec2]]))

(def EPSILON 1e-6)

(def identity-transform [1 0 0 1 0 0])

(defn linear-scale
  [[a b c d]]
  (max (Math/abs a) (Math/abs b) (Math/abs c) (Math/abs d)))

(defn normalize-linear
  [[a b c d]]
  (let [magnitude (linear-scale [a b c d])]
    (if (zero? magnitude)
      [a b c d]
      [(/ a magnitude) (/ b magnitude) (/ c magnitude) (/ d magnitude)])))

(m/=> identity? [:-> TransformationMatrix boolean?])
(defn identity?
  [m]
  (every? (fn [[x t]] (< (Math/abs (- x t)) EPSILON))
          (map vector m identity-transform)))

(m/=> axis-aligned? [:-> TransformationMatrix boolean?])
(defn axis-aligned?
  [[a b c d _e _f]]
  (let [[_ nb nc _] (normalize-linear [a b c d])]
    (and (< (Math/abs nb) EPSILON)
         (< (Math/abs nc) EPSILON))))

(m/=> point [:-> TransformationMatrix Vec2 Vec2])
(defn point
  [[a b c d e f] [x y]]
  [(+ (* a x) (* c y) e)
   (+ (* b x) (* d y) f)])

(m/=> inverse [:-> TransformationMatrix TransformationMatrix])
(defn inverse
  [m]
  (let [[a b c d e f] m
        magnitude (linear-scale [a b c d])
        [na nb nc nd] (normalize-linear [a b c d])
        det (- (* na nd) (* nb nc))
        error (cond
                (or (not (js/isFinite magnitude))
                    (not (js/isFinite det)))
                "Cannot invert a matrix with non-finite values"

                (zero? det)
                "Cannot invert a singular matrix")]
    (when error (throw (ex-info error {:matrix m})))
    (let [i (/ 1 (* magnitude det))]
      [(* nd i)
       (- (* nb i))
       (- (* nc i))
       (* na i)
       (* i (- (* nc f) (* nd e)))
       (* i (- (* nb e) (* na f)))])))

(m/=> inverse-point [:-> TransformationMatrix Vec2 Vec2])
(defn inverse-point
  [m p]
  (point (inverse m) p))

(m/=> offset [:-> TransformationMatrix Vec2 Vec2])
(defn offset
  [[a b c d _e _f] [x y]]
  (let [[ia ib ic id] (take 4 (inverse [a b c d 0 0]))]
    [(+ (* ia x) (* ic y))
     (+ (* ib x) (* id y))]))

(m/=> aabb [:-> TransformationMatrix BBox BBox])
(defn aabb
  [m [min-x min-y max-x max-y]]
  (let [pts (mapv (partial point m)
                  [[min-x min-y] [min-x max-y] [max-x min-y] [max-x max-y]])]
    [(apply min (map first pts))
     (apply min (map second pts))
     (apply max (map first pts))
     (apply max (map second pts))]))

(m/=> translate [:function
                 [:-> Vec2 TransformationMatrix]
                 [:-> number? number? TransformationMatrix]])
(defn translate
  ([x y]
   [1 0 0 1 x y])
  ([[x y]]
   (translate x y)))

(m/=> scale [:-> Vec2 TransformationMatrix])
(defn scale
  [[sx sy]]
  [sx 0 0 sy 0 0])

(m/=> scale-about [:-> Vec2 Vec2 TransformationMatrix])
(defn scale-about
  [ratio pivot]
  (let [[sx sy] ratio
        [cx cy] pivot]
    [sx 0 0 sy (- cx (* sx cx)) (- cy (* sy cy))]))

(m/=> rotate [:function
              [:-> number? TransformationMatrix]
              [:-> number? number? number? TransformationMatrix]])
(defn rotate
  ([deg]
   (rotate deg 0 0))
  ([deg cx cy]
   (let [t (math/to-radians deg)
         cos (Math/cos t)
         sin (Math/sin t)]
     [cos sin (- sin) cos
      (+ cx (- (* cos cx)) (* sin cy))
      (+ cy (- (* sin cx)) (- (* cos cy)))])))

(m/=> skew-x [:-> number? TransformationMatrix])
(defn skew-x
  [deg]
  [1 0 (Math/tan (math/to-radians deg)) 1 0 0])

(m/=> skew-y [:-> number? TransformationMatrix])
(defn skew-y
  [deg]
  [1 (Math/tan (math/to-radians deg)) 0 1 0 0])

(m/=> compose [:->
               TransformationMatrix TransformationMatrix
               TransformationMatrix])
(defn compose
  [[a1 b1 c1 d1 e1 f1] [a2 b2 c2 d2 e2 f2]]
  [(+ (* a1 a2) (* c1 b2))
   (+ (* b1 a2) (* d1 b2))
   (+ (* a1 c2) (* c1 d2))
   (+ (* b1 c2) (* d1 d2))
   (+ (* a1 e2) (* c1 f2) e1)
   (+ (* b1 e2) (* d1 f2) f1)])

(m/=> scale-factor [:-> TransformationMatrix number?])
(defn scale-factor
  [[a b c d _e _f]]
  (* (Math/sqrt (Math/hypot a b))
     (Math/sqrt (Math/hypot c d))))

(m/=> translation? [:-> TransformationMatrix boolean?])
(defn translation?
  [[a b c d _e _f]]
  (every? #(< (Math/abs %) EPSILON) [(dec a) b c (dec d)]))

(m/=> determinant [:-> TransformationMatrix number?])
(defn determinant
  [[a b c d _e _f]]
  (let [magnitude (linear-scale [a b c d])
        [na nb nc nd] (normalize-linear [a b c d])]
    (* magnitude magnitude (- (* na nd) (* nb nc)))))

(m/=> uniform? [:-> TransformationMatrix boolean?])
(defn uniform?
  [[a b c d _e _f]]
  (let [[na nb nc nd] (normalize-linear [a b c d])]
    (every? #(< (Math/abs %) EPSILON)
            [(+ (* na nc) (* nb nd))
             (- (Math/hypot na nb) (Math/hypot nc nd))])))

(m/=> scale-rotation [:-> TransformationMatrix Vec2])
(defn scale-rotation
  [[a b _c _d _e _f]]
  [(math/to-degrees (Math/atan2 b a)) (Math/hypot a b)])

(m/=> antidiagonal? [:-> TransformationMatrix boolean?])
(defn antidiagonal?
  [[a b c d _e _f]]
  (let [[na _ _ nd] (normalize-linear [a b c d])]
    (and (< (Math/abs na) EPSILON)
         (< (Math/abs nd) EPSILON))))
