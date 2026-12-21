import 'ekoo_sdk_method_channel.dart';
import 'models.dart';

/// The Ekoo SDK: configure it once, before the first widget.
class EkooSdk {
  EkooSdk._();

  /// Configures the SDK, once before the first widget, on [environment] (production by default), or on the
  /// server at [baseUrl] (a local one) when given. [widgetVersion] draws every widget of the app: v4 (the
  /// default) or 5.0.0. Called again, it applies to the widgets loaded next: to switch every widget, show the
  /// screen's widgets again.
  static Future<void> configure({
    EkooEnvironment environment = EkooEnvironment.production,
    String? baseUrl,
    required String websiteId,
    String? apiKey,
    EkooWidgetVersion widgetVersion = EkooWidgetVersion.v4,
  }) {
    return EkooSdkPlatform.instance.configure(
      environment: environment,
      baseUrl: baseUrl,
      websiteId: websiteId,
      apiKey: apiKey,
      widgetVersion: widgetVersion,
    );
  }
}

/// The platform interface for the Ekoo SDK plugin.
abstract class EkooSdkPlatform {
  static EkooSdkPlatform _instance = MethodChannelEkooSdk();

  /// The current platform-specific implementation.
  static EkooSdkPlatform get instance => _instance;

  /// Sets the platform-specific implementation (for testing).
  static set instance(EkooSdkPlatform instance) {
    _instance = instance;
  }

  /// Configure the Ekoo SDK with the given parameters.
  Future<void> configure({
    EkooEnvironment environment = EkooEnvironment.production,
    String? baseUrl,
    required String websiteId,
    String? apiKey,
    EkooWidgetVersion widgetVersion = EkooWidgetVersion.v4,
  });
}
