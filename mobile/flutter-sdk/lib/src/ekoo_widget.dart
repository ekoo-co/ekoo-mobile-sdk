import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter/gestures.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import 'models.dart';

/// The Ekoo widget in the page, drawn by the native SDK. Its height follows the widget's (closed, open, with its
/// transcript): nothing is left for a product without a review. Its width is its parent's.
class EkooWidget extends StatefulWidget {
  /// The product identifier to display reviews for.
  final String productId;

  /// The locale for the widget content (e.g. "fr", "en").
  final String locale;

  /// The widget variant (defaults to "default").
  final String variant;

  /// Optional configuration for widget behavior.
  final EkooWidgetOptions? options;

  /// Optional callback invoked when the native widget emits events.
  final void Function(EkooWidgetEvent)? onEvent;

  const EkooWidget({
    super.key,
    required this.productId,
    required this.locale,
    this.variant = 'default',
    this.options,
    this.onEvent,
  });

  @override
  State<EkooWidget> createState() => _EkooWidgetState();
}

class _EkooWidgetState extends State<EkooWidget> {
  // Not 0: a platform view without room would not be laid out, nor measure the widget
  double _height = 1;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: _height,
      child: _EkooPlatformView(
        // Another product, locale, variant or options: another native widget
        key: ValueKey(Object.hash(
            widget.productId, widget.locale, widget.variant, widget.options)),
        viewType: 'co.ekoo.sdk/widget',
        params: _params(widget.productId, widget.locale, widget.variant,
            widget.options),
        onEvent: (event) => widget.onEvent?.call(event),
        onHeight: (height) {
          if (mounted && (height - _height).abs() >= 0.5) {
            setState(() => _height = height < 1 ? 1 : height);
          }
        },
      ),
    );
  }
}

/// Widget 5.0.0's floating bubble, in a corner of the screen over the app (it reads the `sticky` config). It
/// takes no room where it is placed: put it anywhere in the screen it belongs to, outside a list (in a [Stack],
/// for instance). It floats while that screen is shown and leaves with it.
class EkooStickyWidget extends StatelessWidget {
  final String productId;
  final String locale;
  final String variant;
  final EkooWidgetOptions? options;
  final void Function(EkooWidgetEvent)? onEvent;

  const EkooStickyWidget({
    super.key,
    required this.productId,
    required this.locale,
    this.variant = 'default',
    this.options,
    this.onEvent,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 1,
      height: 1,
      child: _EkooPlatformView(
        key: ValueKey(Object.hash(productId, locale, variant, options)),
        viewType: 'co.ekoo.sdk/sticky',
        params: _params(productId, locale, variant, options),
        onEvent: (event) => onEvent?.call(event),
        onHeight: (_) {},
      ),
    );
  }
}

Map<String, dynamic> _params(String productId, String locale, String variant,
        EkooWidgetOptions? options) =>
    {
      'productId': productId,
      'locale': locale,
      'variant': variant,
      if (options != null) 'options': options.toMap(),
    };

class _EkooPlatformView extends StatefulWidget {
  final String viewType;
  final Map<String, dynamic> params;
  final void Function(EkooWidgetEvent) onEvent;
  final void Function(double) onHeight;

  const _EkooPlatformView({
    super.key,
    required this.viewType,
    required this.params,
    required this.onEvent,
    required this.onHeight,
  });

  @override
  State<_EkooPlatformView> createState() => _EkooPlatformViewState();
}

class _EkooPlatformViewState extends State<_EkooPlatformView> {
  MethodChannel? _channel;

  void _onCreated(int viewId) {
    _channel = MethodChannel('co.ekoo.sdk/widget_events_$viewId');
    _channel!.setMethodCallHandler(_handle);
  }

  Future<dynamic> _handle(MethodCall call) async {
    switch (call.method) {
      case 'onEvent':
        widget.onEvent(
            EkooWidgetEvent.fromMap(call.arguments as Map<dynamic, dynamic>));
      case 'onHeight':
        widget.onHeight((call.arguments as num).toDouble());
    }
  }

  @override
  void dispose() {
    _channel?.setMethodCallHandler(null);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (Platform.isAndroid) {
      return PlatformViewLink(
        viewType: widget.viewType,
        surfaceFactory: (context, controller) => AndroidViewSurface(
          controller: controller as AndroidViewController,
          gestureRecognizers: const <Factory<OneSequenceGestureRecognizer>>{},
          hitTestBehavior: PlatformViewHitTestBehavior.opaque,
        ),
        onCreatePlatformView: (params) =>
            PlatformViewsService.initExpensiveAndroidView(
          id: params.id,
          viewType: widget.viewType,
          layoutDirection: TextDirection.ltr,
          creationParams: widget.params,
          creationParamsCodec: const StandardMessageCodec(),
          onFocus: () => params.onFocusChanged(true),
        )
              ..addOnPlatformViewCreatedListener(params.onPlatformViewCreated)
              ..addOnPlatformViewCreatedListener(_onCreated)
              ..create(),
      );
    }
    if (Platform.isIOS) {
      return UiKitView(
        viewType: widget.viewType,
        creationParams: widget.params,
        creationParamsCodec: const StandardMessageCodec(),
        onPlatformViewCreated: _onCreated,
      );
    }
    return const SizedBox.shrink();
  }
}
