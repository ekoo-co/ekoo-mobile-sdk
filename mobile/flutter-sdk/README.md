# Ekoo SDK for Flutter

Shows Ekoo's native audio review widgets (SwiftUI on iOS, Jetpack Compose on Android) in a Flutter app.

Requires Flutter 3.19, iOS 16 and Android 8.0. [Installation](https://app.ekoo.co/documentation/mobile-sdk/installation#flutter) covers the `pubspec.yaml`, `Podfile` and Gradle settings.

```dart
import 'package:ekoo_sdk/ekoo_sdk.dart';
import 'package:flutter/material.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await EkooSdk.configure(websiteId: 'YOUR_WEBSITE_ID', widgetVersion: EkooWidgetVersion.v5);
  runApp(const MaterialApp(home: Scaffold(body: ProductReview(sku: 'YOUR_PRODUCT_ID'))));
}

class ProductReview extends StatelessWidget {
  const ProductReview({super.key, required this.sku});

  final String sku;

  @override
  Widget build(BuildContext context) =>
      EkooWidget(productId: sku, locale: 'fr', onEvent: (event) => debugPrint(event.type.name));
}
```

[Documentation](https://app.ekoo.co/documentation/mobile-sdk) · [API reference](https://app.ekoo.co/documentation/mobile-sdk/reference#flutter) · [Sample app](../demo-flutter)
