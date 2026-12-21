import 'package:flutter/services.dart';

import 'ekoo_sdk_platform.dart';
import 'models.dart';

/// MethodChannel-based implementation of [EkooSdkPlatform].
class MethodChannelEkooSdk extends EkooSdkPlatform {
  static const MethodChannel _channel = MethodChannel('co.ekoo.sdk/main');

  @override
  Future<void> configure({
    EkooEnvironment environment = EkooEnvironment.production,
    String? baseUrl,
    required String websiteId,
    String? apiKey,
    EkooWidgetVersion widgetVersion = EkooWidgetVersion.v4,
  }) async {
    await _channel.invokeMethod('configure', {
      'environment': environment.name,
      if (baseUrl != null && baseUrl.isNotEmpty) 'baseUrl': baseUrl,
      'websiteId': websiteId,
      if (apiKey != null) 'apiKey': apiKey,
      'widgetVersion': widgetVersion.name,
    });
  }
}
