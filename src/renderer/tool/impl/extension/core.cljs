(ns renderer.tool.impl.extension.core
  (:require
   [re-frame.core :as rf]
   [renderer.action.events :as-alias action.events]
   [renderer.tool.impl.extension.arc]
   [renderer.tool.impl.extension.blob]
   [renderer.tool.impl.extension.multiline-text]
   [renderer.tool.impl.extension.regular-polygon]))

(rf/dispatch [::action.events/register-action-group
              {:id :tools/extensions
               :icon "extension"
               :label [::extensions "Extensions"]
               :actions [:tool/arc
                         :tool/regular-polygon
                         :tool/multiline-text]}])
