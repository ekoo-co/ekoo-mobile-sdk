require 'json'

package = JSON.parse(File.read(File.join(__dir__, 'package.json')))

Pod::Spec.new do |s|
  s.name         = "ekoo-react-native-sdk"
  s.version      = package['version']
  s.summary      = package['description']
  s.homepage     = "https://github.com/ekoo-co/ekoo-mobile-sdk"
  s.license      = package['license']
  s.author       = "Ekoo"
  s.source       = { :git => "https://github.com/ekoo-co/ekoo-mobile-sdk.git", :tag => "v#{s.version}" }

  s.ios.deployment_target = '16.0'
  s.swift_version = '5.9'

  s.source_files = "ios/**/*.{swift,h,m}"

  install_modules_dependencies(s)
  # Released together, from the same tag
  s.dependency "EkooSDK", s.version.to_s
end
