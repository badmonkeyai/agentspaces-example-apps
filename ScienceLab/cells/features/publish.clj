(.publishAsset console
  {:name "science-features" :version "synthetic-v1" :group "sciencelab" :space "data"
   :shape "sciencelab.feature.v1" :schema Feature :snapshot features
   :description (str "Quality-checked features; source publication " source-revision)
   :entrySpace "features" :entryType Feature})
