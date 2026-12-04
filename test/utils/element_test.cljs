(ns utils.element-test
  (:require
   [cljs.test :refer-macros [deftest testing is]]
   [renderer.utils.element :as utils.element]))

(deftest test-root?
  (testing "is root element"
    (is (true? (utils.element/root? {:type :element
                                     :tag :canvas})))
    (is (false? (utils.element/root? {:type :element
                                      :tag :rect})))))

(deftest test-normalize
  (testing "element normalization"
    (is (= (utils.element/normalize {:tag :text
                                     :content []
                                     :foo nil
                                     :locked true
                                     :attrs {:x 10
                                             :y "20"}})
           {:tag :text
            :type :element
            :visible true
            :children []
            :selected-handles #{}
            :attrs {:x "10"
                    :y "20"}}))))
