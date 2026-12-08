#!/usr/bin/env ruby
# Haber Akışı widget uzantısını (HaberWidget, WidgetKit) Runner.xcodeproj'a ekler — yalnız CI derlemesinde çalışır,
# depodaki proje dosyası değişmez (Flutter'ın projesine elle dokunmamak için).
#
# Ortam: VERSION, BUILD_NUMBER, APPLE_TEAM_ID, WIDGET_PROFILE (asc_signing.py), FIREBASE_IOS_API_KEY (isteğe bağlı)
# Kullanım (ios/ klasöründe): ruby scripts/add_widget_target.rb
require 'xcodeproj'

project_path = 'Runner.xcodeproj'
project = Xcodeproj::Project.open(project_path)
if project.targets.any? { |t| t.name == 'HaberWidget' }
  puts 'HaberWidget zaten var'
  exit 0
end

app = project.targets.find { |t| t.name == 'Runner' } or abort('Runner hedefi yok')
widget = project.new_target(:app_extension, 'HaberWidget', :ios, '17.0', nil, :swift)

group = project.main_group.new_group('HaberWidget', 'HaberWidget')
swift = group.new_reference('HaberWidget.swift')
group.new_reference('Info.plist')
widget.add_file_references([swift])
widget.add_system_framework(%w[WidgetKit SwiftUI])

widget.build_configurations.each do |c|
  bs = c.build_settings
  bs['PRODUCT_BUNDLE_IDENTIFIER'] = 'akinai.app1.widget'
  bs['PRODUCT_NAME'] = 'HaberWidget'
  bs['INFOPLIST_FILE'] = 'HaberWidget/Info.plist'
  bs['GENERATE_INFOPLIST_FILE'] = 'NO'
  bs['SWIFT_VERSION'] = '5.0'
  bs['IPHONEOS_DEPLOYMENT_TARGET'] = '17.0'
  bs['TARGETED_DEVICE_FAMILY'] = '1,2'
  bs['MARKETING_VERSION'] = ENV.fetch('VERSION', '1.0.0')
  bs['CURRENT_PROJECT_VERSION'] = ENV.fetch('BUILD_NUMBER', '1')
  bs['FIRESTORE_API_KEY'] = ENV.fetch('FIREBASE_IOS_API_KEY', '')
  bs['SKIP_INSTALL'] = 'YES'
  bs['APPLICATION_EXTENSION_API_ONLY'] = 'YES'
  bs['LD_RUNPATH_SEARCH_PATHS'] = ['$(inherited)', '@executable_path/Frameworks', '@executable_path/../../Frameworks']
  bs['ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME'] = ''
  bs['CODE_SIGN_STYLE'] = 'Manual'
  bs['DEVELOPMENT_TEAM'] = ENV.fetch('APPLE_TEAM_ID', '')
  bs['CODE_SIGN_IDENTITY'] = 'Apple Distribution'
  bs['CODE_SIGN_IDENTITY[sdk=iphoneos*]'] = 'Apple Distribution'
  bs['PROVISIONING_PROFILE_SPECIFIER'] = ENV.fetch('WIDGET_PROFILE', '')
end

# Runner widget'a bağımlı; uzantı "Embed Foundation Extensions" (PlugIns) aşamasıyla gömülür.
app.add_dependency(widget)
embed = app.copy_files_build_phases.find { |p| p.name == 'Embed Foundation Extensions' } ||
        app.new_copy_files_build_phase('Embed Foundation Extensions')
embed.symbol_dst_subfolder_spec = :plug_ins
bf = embed.add_file_reference(widget.product_reference, true)
bf.settings = { 'ATTRIBUTES' => ['RemoveHeadersOnCopy'] }

# Flutter "Thin Binary" betiğinden ÖNCE gömülmeli (aksi halde Xcode "Cycle inside Runner" hatası verir).
phases = app.build_phases
phases.delete(embed)
thin = phases.index { |p| p.respond_to?(:name) && p.name == 'Thin Binary' }
phases.insert(thin || phases.length, embed)

project.save
puts "HaberWidget eklendi (sürüm #{ENV['VERSION']} / #{ENV['BUILD_NUMBER']}, profil: #{ENV['WIDGET_PROFILE'].to_s.empty? ? 'YOK' : 'var'})"
puts 'Runner aşamaları: ' + app.build_phases.map { |p| p.respond_to?(:name) && p.name ? p.name : p.class.name.split('::').last }.join(' → ')
