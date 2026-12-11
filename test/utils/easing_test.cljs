(ns utils.easing-test
  (:require
   [cljs.test :refer-macros [deftest testing are is]]
   [clojure.string :as string]
   [renderer.utils.easing :as utils.easing]))

(deftest test-values-count
  (testing "number of values in `values` attribute"
    (are [x y] (= x y)
      2 (utils.easing/values-count nil)
      2 (utils.easing/values-count "")
      2 (utils.easing/values-count "10")
      2 (utils.easing/values-count "0;100")
      3 (utils.easing/values-count "0;50;100")
      2 (utils.easing/values-count "10;;20")
      3 (utils.easing/values-count "10;20;30;"))))

(deftest test->even-spaced
  (testing "evenly spaced keyTimes/keyPoints lists"
    (are [x y] (= x y)
      "0;1"
      (utils.easing/->even-spaced 2)

      "0;0.5;1"
      (utils.easing/->even-spaced 3)

      "0;0.25;0.5;0.75;1"
      (utils.easing/->even-spaced 5)

      "0;0.125;0.25;0.375;0.5;0.625;0.75;0.875;1"
      (utils.easing/->even-spaced 9))))

(deftest test->key-splines
  (testing "keySplines repeat the preset spline per interval"
    (are [x y] (= x y)
      "0.25 0.1 0.25 1"
      (utils.easing/->key-splines :ease 2)

      "0.25 0.1 0.25 1;0.25 0.1 0.25 1"
      (utils.easing/->key-splines :ease 3)

      "0.645 0.045 0.355 1"
      (utils.easing/->key-splines :ease-in-out-quad 2)

      "0.12 0 0.39 0;0.12 0 0.39 0"
      (utils.easing/->key-splines :ease-in-sine 3)))

  (testing "every preset yields n-1 splines of four control points"
    (are [n] (every? (fn [[k _]]
                       (let [splines (-> (utils.easing/->key-splines k n)
                                         (string/split #";"))]
                         (and (= (count splines) (dec n))
                              (every? #(= 4 (count (string/split % #" ")))
                                      splines))))
                     utils.easing/spline-presets) 2 3 5))

  (testing "every preset is a bezier with control points in [0,1]"
    (is (every? #(and (= 4 (count %))
                      (every? (fn [v] (<= 0 v 1)) %))
                (vals utils.easing/spline-presets)))))
