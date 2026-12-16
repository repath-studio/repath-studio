(ns generators
  (:require
   [clojure.test.check.generators :as gen]
   [renderer.utils.matrix :as utils.matrix]))

(def coord (gen/fmap double (gen/choose -100 100)))

(def nz-coord (gen/such-that (complement zero?) coord))

(def point (gen/tuple coord coord))

(def bbox
  (gen/fmap (fn [x1 x2 y1 y2]
              [x1 y1 (max x1 x2) (max y1 y2)])
            (gen/tuple coord coord coord coord)))

(def matrix
  (gen/fmap (fn [[tx ty sx sy deg]]
              (-> (utils.matrix/translate tx ty)
                  (utils.matrix/compose (utils.matrix/scale [sx sy]))
                  (utils.matrix/compose (utils.matrix/rotate deg))))
            (gen/tuple coord coord nz-coord nz-coord coord)))
