Pod::Spec.new do |s|
  s.name             = 'ekoo_sdk'
  s.version          = '0.5.1'
  s.summary          = 'Flutter plugin wrapper for the Ekoo mobile SDK.'
  s.description      = 'Wraps the native EkooSDK for use in Flutter applications.'
  s.homepage         = 'https://ekoo.co'
  s.license          = { :type => 'Apache-2.0', :file => '../LICENSE' }
  s.author           = { 'Ekoo' => 'dev@ekoo.co' }
  s.source           = { :path => '.' }
  s.source_files     = 'Classes/**/*'
  s.dependency 'Flutter'
  # Released together, from the same tag
  s.dependency 'EkooSDK', s.version.to_s
  s.platform         = :ios, '16.0'
  s.swift_version    = '5.9'

  s.pod_target_xcconfig = { 'DEFINES_MODULE' => 'YES' }
end
