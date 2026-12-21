# Ekoo SDK Flutter Example

Placeholder for a minimal Flutter example app demonstrating the `ekoo_sdk` plugin.

## Usage

```dart
import 'package:ekoo_sdk/ekoo_sdk.dart';

// Initialize the SDK
await EkooSdkPlatform.instance.configure(
  baseUrl: 'https://api.ekoo.co',
  websiteId: 'your-website-id',
  apiKey: 'your-api-key',
);

// Use the widget
EkooWidget(
  productId: 'product-123',
  locale: 'fr',
  options: EkooWidgetOptions(
    autoplay: false,
    showTranscript: true,
  ),
  onEvent: (event) {
    print('Ekoo event: ${event.type}');
  },
)
```
