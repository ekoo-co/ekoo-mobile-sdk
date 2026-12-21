import React, { useCallback, useEffect, useState } from 'react';
import {
  ScrollView,
  StatusBar,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { EkooSdk, EkooStickyWidget, EkooWidget } from '@ekoo/react-native-sdk';
import type { EkooWidgetEvent, EkooWidgetVersion } from '@ekoo/react-native-sdk';

/**
 * Launch overrides, from the native launch (iOS: SIMCTL_CHILD_EKOO_*; Android: intent extras EKOO_*):
 * EKOO_ENV (production | preproduction | local), EKOO_BASE_URL (the local server), EKOO_WEBSITE_ID,
 * EKOO_PRODUCT_ID, EKOO_WIDGET_VERSION (v4 | v5), EKOO_AUTOPLAY=1, EKOO_ALWAYS_OPEN=1, EKOO_STICKY=1 (the bubble,
 * with the sticky product EKOO_STICKY_PRODUCT_ID). The widget is drawn at launch. Local is the gallery mock
 * (port 8789: `adb reverse tcp:8789 tcp:8789` on Android).
 */
type LaunchProps = Record<string, string | undefined>;

type DemoEnvironment = 'production' | 'preproduction' | 'local';

const ENVIRONMENTS: { id: DemoEnvironment; label: string; host: string }[] = [
  { id: 'production', label: 'Production', host: 'app.ekoo.co' },
  { id: 'preproduction', label: 'Préproduction', host: 'app.ekoo.dev' },
  { id: 'local', label: 'Local', host: 'serveur de test' },
];

/** The demo's site and products on each environment */
const SAMPLES: Record<DemoEnvironment, { websiteId: string; productId: string; stickyProductId: string }> = {
  production: { websiteId: '393788c2-e083-470d-8bcd-79c08653e687', productId: 'homepage_ekoo_johann', stickyProductId: 'homepage_ekoo_johann' },
  preproduction: { websiteId: '393788c2-e083-470d-8bcd-79c08653e687', productId: 'homepage_ekoo_johann', stickyProductId: 'homepage_ekoo_johann' },
  local: { websiteId: 'demo', productId: 'p-avatar+da-vert', stickyProductId: 's-glass' },
};

function launchEnvironment(value?: string): DemoEnvironment {
  return value === 'preproduction' || value === 'local' ? value : 'production';
}

interface Shown {
  environment: DemoEnvironment;
  productId: string;
  stickyProductId: string;
  version: EkooWidgetVersion;
  autoplay: boolean;
  alwaysOpen: boolean;
  sticky: boolean;
  nonce: number;
}

function App(launch: LaunchProps): React.JSX.Element {
  return (
    <SafeAreaProvider>
      <ProductPage {...launch} />
    </SafeAreaProvider>
  );
}

function ProductPage(launch: LaunchProps): React.JSX.Element {
  const firstEnvironment = launchEnvironment(launch.EKOO_ENV);
  const sample = SAMPLES[firstEnvironment];
  const [environment, setEnvironment] = useState<DemoEnvironment>(firstEnvironment);
  const [baseUrl, setBaseUrl] = useState(launch.EKOO_BASE_URL ?? 'http://localhost:8789');
  const [websiteId, setWebsiteId] = useState(launch.EKOO_WEBSITE_ID ?? sample.websiteId);
  const [productId, setProductId] = useState(launch.EKOO_PRODUCT_ID ?? sample.productId);
  const [stickyProductId, setStickyProductId] = useState(
    launch.EKOO_STICKY_PRODUCT_ID ?? sample.stickyProductId,
  );
  const [locale, setLocale] = useState('fr');
  const [version, setVersion] = useState<EkooWidgetVersion>(
    launch.EKOO_WIDGET_VERSION === 'v4' ? 'v4' : 'v5',
  );
  const [autoplay, setAutoplay] = useState(launch.EKOO_AUTOPLAY === '1');
  const [alwaysOpen, setAlwaysOpen] = useState(launch.EKOO_ALWAYS_OPEN === '1');
  const [sticky, setSticky] = useState(launch.EKOO_STICKY === '1');
  const [shown, setShown] = useState<Shown | null>(null);
  const [events, setEvents] = useState<string[]>([]);

  const handleEvent = useCallback((event: EkooWidgetEvent) => {
    const parts = [
      event.type,
      event.milestone,
      event.reason,
      event.review?.reviewer.fullName,
      event.error,
    ].filter(Boolean);
    setEvents(prev => [parts.join(' | '), ...prev].slice(0, 25));
  }, []);

  const chooseEnvironment = useCallback((next: DemoEnvironment) => {
    setEnvironment(next);
    setWebsiteId(SAMPLES[next].websiteId);
    setProductId(SAMPLES[next].productId);
    setStickyProductId(SAMPLES[next].stickyProductId);
  }, []);

  const render = useCallback(() => {
    EkooSdk.configure(
      environment === 'local'
        ? { baseUrl, websiteId, widgetVersion: version }
        : { environment, websiteId, widgetVersion: version },
    );
    setEvents([]);
    setShown(prev => ({
      environment,
      productId,
      stickyProductId,
      version,
      autoplay,
      alwaysOpen,
      sticky,
      nonce: (prev?.nonce ?? 0) + 1,
    }));
  }, [environment, baseUrl, websiteId, version, productId, stickyProductId, autoplay, alwaysOpen, sticky]);

  // Drawn at launch
  useEffect(() => {
    render();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const key = shown ? `${shown.version}-${shown.nonce}` : '';

  return (
    <SafeAreaView style={styles.container}>
      <StatusBar barStyle="dark-content" />
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.header}>
          <Text style={styles.title}>Fiche produit</Text>
          {shown && shown.environment !== 'production' && (
            <View style={[styles.badge, shown.environment === 'local' && styles.badgeLocal]}>
              <Text style={styles.badgeText}>
                {ENVIRONMENTS.find(e => e.id === shown.environment)?.label}
              </Text>
            </View>
          )}
        </View>
        <View style={styles.photo}>
          <Text style={styles.photoText}>Photo produit</Text>
        </View>
        <Text style={styles.productName}>Produit de démonstration</Text>

        {shown && (
          <EkooWidget
            key={`widget-${key}`}
            productId={shown.productId}
            locale={locale}
            options={{ autoplay: shown.autoplay, alwaysOpen: shown.alwaysOpen }}
            onEvent={handleEvent}
          />
        )}

        <Text style={styles.body}>
          Caractéristiques, composition et conseils de préparation : le texte de la fiche produit
          continue sous le widget.
        </Text>

        <Text style={styles.sectionTitle}>Environnement</Text>
        <View style={styles.segment}>
          {ENVIRONMENTS.map(e => (
            <TouchableOpacity
              key={e.id}
              style={[styles.segmentItem, environment === e.id && styles.segmentItemOn]}
              onPress={() => chooseEnvironment(e.id)}>
              <Text style={[styles.segmentLabel, environment === e.id && styles.segmentLabelOn]}>
                {e.label}
              </Text>
              <Text style={styles.segmentHost}>{e.host}</Text>
            </TouchableOpacity>
          ))}
        </View>
        {environment === 'local' && (
          <TextInput style={styles.input} value={baseUrl} onChangeText={setBaseUrl} placeholder="Serveur" />
        )}

        <Text style={styles.sectionTitle}>Widget</Text>
        <View style={styles.row}>
          {(['v4', 'v5'] as EkooWidgetVersion[]).map(v => (
            <TouchableOpacity
              key={v}
              style={[styles.chip, version === v && styles.chipOn]}
              onPress={() => setVersion(v)}>
              <Text style={[styles.chipText, version === v && styles.chipTextOn]}>{v}</Text>
            </TouchableOpacity>
          ))}
        </View>
        <Toggle label="Lecture auto" value={autoplay} onChange={setAutoplay} />
        <Toggle label="Toujours ouvert" value={alwaysOpen} onChange={setAlwaysOpen} />
        <Toggle label="Bulle flottante (v5)" value={sticky} onChange={setSticky} />
        <TextInput style={styles.input} value={productId} onChangeText={setProductId} placeholder="Produit" />
        <TextInput
          style={styles.input}
          value={stickyProductId}
          onChangeText={setStickyProductId}
          placeholder="Produit de la bulle"
        />
        <View style={styles.row}>
          <TextInput style={[styles.input, styles.flex]} value={locale} onChangeText={setLocale} placeholder="Langue" />
          <TextInput style={[styles.input, styles.flex]} value={websiteId} onChangeText={setWebsiteId} placeholder="Website ID" />
        </View>
        <TouchableOpacity style={styles.button} onPress={render}>
          <Text style={styles.buttonText}>Afficher</Text>
        </TouchableOpacity>

        <Text style={styles.sectionTitle}>Événements</Text>
        {events.length === 0 ? (
          <Text style={styles.emptyText}>Aucun événement pour l'instant.</Text>
        ) : (
          events.map((e, i) => (
            <Text key={i} style={styles.eventText}>
              {e}
            </Text>
          ))
        )}
      </ScrollView>

      {shown?.sticky && shown.version === 'v5' && (
        <EkooStickyWidget
          key={`sticky-${key}`}
          productId={shown.stickyProductId}
          locale={locale}
          onEvent={handleEvent}
        />
      )}
    </SafeAreaView>
  );
}

function Toggle(props: { label: string; value: boolean; onChange: (v: boolean) => void }) {
  return (
    <View style={styles.toggle}>
      <Text style={styles.toggleText}>{props.label}</Text>
      <Switch value={props.value} onValueChange={props.onChange} />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#f4f5f8' },
  content: { padding: 16, paddingBottom: 120 },
  header: { flexDirection: 'row', alignItems: 'center', gap: 10, marginBottom: 12 },
  title: { fontSize: 24, fontWeight: '700' },
  badge: { backgroundColor: '#f0a020', borderRadius: 10, paddingHorizontal: 8, paddingVertical: 3 },
  badgeLocal: { backgroundColor: '#6b7280' },
  badgeText: { color: '#fff', fontSize: 12, fontWeight: '700' },
  segment: { flexDirection: 'row', backgroundColor: '#e3e5ea', borderRadius: 10, padding: 3, marginBottom: 8 },
  segmentItem: { flex: 1, alignItems: 'center', paddingVertical: 7, borderRadius: 8 },
  segmentItemOn: { backgroundColor: '#fff' },
  segmentLabel: { fontSize: 13, fontWeight: '600', color: '#555' },
  segmentLabelOn: { color: '#111' },
  segmentHost: { fontSize: 10, color: '#888', marginTop: 1 },
  photo: {
    height: 180,
    borderRadius: 12,
    backgroundColor: '#e3e5ea',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 12,
  },
  photoText: { color: '#777' },
  productName: { fontSize: 17, fontWeight: '700', marginBottom: 16 },
  body: { fontSize: 14, color: '#555', marginTop: 16, lineHeight: 20 },
  sectionTitle: { fontSize: 13, fontWeight: '600', color: '#888', marginTop: 24, marginBottom: 8 },
  row: { flexDirection: 'row', gap: 8, marginBottom: 8 },
  flex: { flex: 1 },
  chip: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 16, backgroundColor: '#e3e5ea' },
  chipOn: { backgroundColor: '#111' },
  chipText: { fontWeight: '600', color: '#111' },
  chipTextOn: { color: '#fff' },
  toggle: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 },
  toggleText: { fontSize: 15 },
  input: {
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    backgroundColor: '#fff',
    marginBottom: 8,
  },
  button: { backgroundColor: '#111', borderRadius: 8, paddingVertical: 14, alignItems: 'center', marginTop: 4 },
  buttonText: { color: '#fff', fontWeight: '600', fontSize: 15 },
  emptyText: { fontSize: 13, color: '#888' },
  eventText: { fontSize: 12, fontFamily: 'Menlo', color: '#555', marginBottom: 2 },
});

export default App;
