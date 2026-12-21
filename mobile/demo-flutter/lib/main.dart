import 'package:ekoo_sdk/ekoo_sdk.dart';
import 'package:flutter/material.dart';

/// Build-time overrides (`flutter run --dart-define=EKOO_ENV=local ...`): EKOO_ENV (production | preproduction |
/// local), EKOO_BASE_URL (the local server), EKOO_WIDGET_VERSION (v4 | v5), EKOO_AUTOPLAY=1, EKOO_ALWAYS_OPEN=1,
/// EKOO_STICKY=1. The widget is drawn at launch. Local is a server on the Mac (port 8789: `adb reverse tcp:8789
/// tcp:8789` on Android).
const _env = String.fromEnvironment('EKOO_ENV', defaultValue: 'production');
const _baseUrl = String.fromEnvironment('EKOO_BASE_URL', defaultValue: 'http://localhost:8789');
const _version = String.fromEnvironment('EKOO_WIDGET_VERSION', defaultValue: 'v5');
const _autoplay = String.fromEnvironment('EKOO_AUTOPLAY') == '1';
const _alwaysOpen = String.fromEnvironment('EKOO_ALWAYS_OPEN') == '1';
const _sticky = String.fromEnvironment('EKOO_STICKY') == '1';

void main() {
  runApp(const DemoApp());
}

class DemoApp extends StatelessWidget {
  const DemoApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Ekoo SDK Demo',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF111111)),
        scaffoldBackgroundColor: const Color(0xFFF4F5F8),
        useMaterial3: true,
      ),
      home: const ProductPage(),
    );
  }
}

enum DemoEnvironment {
  production('Production', 'app.ekoo.co'),
  preproduction('Préproduction', 'app.ekoo.dev'),
  local('Local', 'serveur de test');

  final String label;
  final String host;
  const DemoEnvironment(this.label, this.host);

  /// The demo's site and products here
  ({String websiteId, String productId, String stickyProductId}) get sample => this == local
      ? (websiteId: 'demo', productId: 'p-avatar+da-vert', stickyProductId: 's-glass')
      : (websiteId: '393788c2-e083-470d-8bcd-79c08653e687', productId: 'homepage_ekoo_johann', stickyProductId: 'homepage_ekoo_johann');
}

class _Shown {
  final DemoEnvironment environment;
  final String productId;
  final String stickyProductId;
  final String locale;
  final EkooWidgetVersion version;
  final bool autoplay;
  final bool alwaysOpen;
  final bool sticky;
  final int nonce;

  const _Shown(this.environment, this.productId, this.stickyProductId, this.locale, this.version, this.autoplay,
      this.alwaysOpen, this.sticky, this.nonce);
}

class ProductPage extends StatefulWidget {
  const ProductPage({super.key});

  @override
  State<ProductPage> createState() => _ProductPageState();
}

class _ProductPageState extends State<ProductPage> {
  static final _firstEnvironment =
      DemoEnvironment.values.firstWhere((e) => e.name == _env, orElse: () => DemoEnvironment.production);
  DemoEnvironment _environment0 = _firstEnvironment;
  final _baseUrl0 = TextEditingController(text: _baseUrl);
  final _websiteId0 = TextEditingController(text: _firstEnvironment.sample.websiteId);
  final _productId0 = TextEditingController(text: _firstEnvironment.sample.productId);
  final _stickyProductId0 = TextEditingController(text: _firstEnvironment.sample.stickyProductId);
  final _locale0 = TextEditingController(text: 'fr');
  EkooWidgetVersion _version0 = _version == 'v4' ? EkooWidgetVersion.v4 : EkooWidgetVersion.v5;
  bool _autoplay0 = _autoplay;
  bool _alwaysOpen0 = _alwaysOpen;
  bool _sticky0 = _sticky;

  _Shown? _shown;
  final List<String> _events = [];

  @override
  void initState() {
    super.initState();
    _render();
  }

  Future<void> _render() async {
    final environment = _environment0;
    await EkooSdk.configure(
      environment: environment == DemoEnvironment.preproduction
          ? EkooEnvironment.preproduction
          : EkooEnvironment.production,
      baseUrl: environment == DemoEnvironment.local ? _baseUrl0.text.trim() : null,
      websiteId: _websiteId0.text.trim(),
      widgetVersion: _version0,
    );
    if (!mounted) return;
    setState(() {
      _events.clear();
      _shown = _Shown(environment, _productId0.text.trim(), _stickyProductId0.text.trim(), _locale0.text.trim(),
          _version0, _autoplay0, _alwaysOpen0, _sticky0, (_shown?.nonce ?? 0) + 1);
    });
  }

  void _chooseEnvironment(DemoEnvironment environment) {
    setState(() {
      _environment0 = environment;
      _websiteId0.text = environment.sample.websiteId;
      _productId0.text = environment.sample.productId;
      _stickyProductId0.text = environment.sample.stickyProductId;
    });
  }

  void _onEvent(EkooWidgetEvent event) {
    final parts = [
      event.type.name,
      event.milestone?.name,
      event.reason,
      event.review?.reviewer.fullName,
      event.error,
    ].whereType<String>();
    setState(() {
      _events.insert(0, parts.join(' | '));
      if (_events.length > 25) _events.removeLast();
    });
  }

  @override
  Widget build(BuildContext context) {
    final shown = _shown;
    return Scaffold(
      body: SafeArea(
        child: Stack(
          children: [
            ListView(
              padding: const EdgeInsets.fromLTRB(16, 16, 16, 120),
              children: [
                Row(
                  children: [
                    const Text('Fiche produit', style: TextStyle(fontSize: 24, fontWeight: FontWeight.w700)),
                    if (shown != null && shown.environment != DemoEnvironment.production) ...[
                      const SizedBox(width: 10),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                        decoration: BoxDecoration(
                          color: shown.environment == DemoEnvironment.local
                              ? const Color(0xFF6B7280)
                              : const Color(0xFFF0A020),
                          borderRadius: BorderRadius.circular(10),
                        ),
                        child: Text(shown.environment.label,
                            style: const TextStyle(color: Colors.white, fontSize: 12, fontWeight: FontWeight.w700)),
                      ),
                    ],
                  ],
                ),
                const SizedBox(height: 12),
                Container(
                  height: 180,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    color: const Color(0xFFE3E5EA),
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: const Text('Photo produit', style: TextStyle(color: Color(0xFF777777))),
                ),
                const SizedBox(height: 12),
                const Text('Produit de démonstration',
                    style: TextStyle(fontSize: 17, fontWeight: FontWeight.w700)),
                const SizedBox(height: 16),
                if (shown != null)
                  EkooWidget(
                    key: ValueKey('widget-${shown.nonce}'),
                    productId: shown.productId,
                    locale: shown.locale,
                    options: EkooWidgetOptions(autoplay: shown.autoplay, alwaysOpen: shown.alwaysOpen),
                    onEvent: _onEvent,
                  ),
                const SizedBox(height: 16),
                const Text(
                  'Caractéristiques, composition et conseils de préparation : le texte de la fiche '
                  'produit continue sous le widget.',
                  style: TextStyle(fontSize: 14, color: Color(0xFF555555), height: 1.4),
                ),
                const SizedBox(height: 24),
                const _Section('Environnement'),
                SegmentedButton<DemoEnvironment>(
                  showSelectedIcon: false,
                  segments: [
                    for (final e in DemoEnvironment.values)
                      ButtonSegment(
                        value: e,
                        label: Column(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Text(e.label, style: const TextStyle(fontSize: 13)),
                            Text(e.host, style: const TextStyle(fontSize: 10, color: Color(0xFF888888))),
                          ],
                        ),
                      ),
                  ],
                  selected: {_environment0},
                  onSelectionChanged: (s) => _chooseEnvironment(s.first),
                ),
                const SizedBox(height: 8),
                if (_environment0 == DemoEnvironment.local) _Field(_baseUrl0, 'Serveur'),
                const SizedBox(height: 8),
                const _Section('Widget'),
                Row(
                  children: [
                    for (final v in EkooWidgetVersion.values) ...[
                      ChoiceChip(
                        label: Text(v.name),
                        selected: _version0 == v,
                        onSelected: (_) => setState(() => _version0 = v),
                      ),
                      const SizedBox(width: 8),
                    ],
                  ],
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Lecture auto'),
                  value: _autoplay0,
                  onChanged: (v) => setState(() => _autoplay0 = v),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Toujours ouvert'),
                  value: _alwaysOpen0,
                  onChanged: (v) => setState(() => _alwaysOpen0 = v),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Bulle flottante (v5)'),
                  value: _sticky0,
                  onChanged: (v) => setState(() => _sticky0 = v),
                ),
                _Field(_productId0, 'Produit'),
                _Field(_stickyProductId0, 'Produit de la bulle'),
                Row(
                  children: [
                    Expanded(child: _Field(_locale0, 'Langue')),
                    const SizedBox(width: 8),
                    Expanded(child: _Field(_websiteId0, 'Website ID')),
                  ],
                ),
                const SizedBox(height: 4),
                FilledButton(onPressed: _render, child: const Text('Afficher')),
                const SizedBox(height: 24),
                const _Section('Événements'),
                if (_events.isEmpty)
                  const Text("Aucun événement pour l'instant.",
                      style: TextStyle(fontSize: 13, color: Color(0xFF888888)))
                else
                  for (final e in _events)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 2),
                      child: Text(e,
                          style: const TextStyle(
                              fontSize: 12, fontFamily: 'monospace', color: Color(0xFF555555))),
                    ),
              ],
            ),
            if (shown != null && shown.sticky && shown.version == EkooWidgetVersion.v5)
              EkooStickyWidget(
                key: ValueKey('sticky-${shown.nonce}'),
                productId: shown.stickyProductId,
                locale: shown.locale,
                onEvent: _onEvent,
              ),
          ],
        ),
      ),
    );
  }
}

class _Section extends StatelessWidget {
  final String title;
  const _Section(this.title);

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(bottom: 8),
        child: Text(title,
            style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: Color(0xFF888888))),
      );
}

class _Field extends StatelessWidget {
  final TextEditingController controller;
  final String label;
  const _Field(this.controller, this.label);

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(bottom: 8),
        child: TextField(
          controller: controller,
          decoration: InputDecoration(
            labelText: label,
            isDense: true,
            filled: true,
            fillColor: Colors.white,
            border: OutlineInputBorder(borderRadius: BorderRadius.circular(8)),
          ),
        ),
      );
}
