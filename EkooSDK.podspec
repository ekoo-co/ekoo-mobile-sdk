# At the root of the repository: CocoaPods reads a pod's spec there when the app takes it from Git, see
# docs/mobile-sdk/distribution.md. The demos take this same spec from their checkout (`:path`).
Pod::Spec.new do |s|
  s.name             = 'EkooSDK'
  s.version          = '0.4.1'
  s.summary          = 'Ekoo native iOS SDK: the audio reviews widget of a product.'
  s.homepage         = 'https://ekoo.co'
  s.license          = { :type => 'Apache-2.0', :file => 'LICENSE' }
  s.author           = { 'Ekoo' => 'dev@ekoo.co' }
  s.platform         = :ios, '16.0'
  s.swift_version    = '6.0'
  s.source           = { :git => 'https://github.com/ekoo-co/ekoo-mobile-sdk.git', :tag => "v#{s.version}" }
  s.source_files     = 'mobile/ios-sdk/Sources/EkooSDK/**/*.swift'
  # What the SDK collects, for the app's privacy report
  s.resource_bundles = { 'EkooSDK_Privacy' => ['mobile/ios-sdk/Sources/EkooSDK/PrivacyInfo.xcprivacy'] }
end
