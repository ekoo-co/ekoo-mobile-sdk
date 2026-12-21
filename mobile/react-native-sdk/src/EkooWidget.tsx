import React, { useCallback, useState } from 'react';
import {
  requireNativeComponent,
  StyleSheet,
  type NativeSyntheticEvent,
} from 'react-native';
import type {
  EkooStickyWidgetProps,
  EkooWidgetEvent,
  EkooWidgetProps,
} from './types';

interface NativeProps {
  productId: string;
  locale: string;
  variant: string;
  options: string; // JSON-encoded EkooWidgetOptions
  onWidgetEvent?: (event: NativeSyntheticEvent<EkooWidgetEvent>) => void;
  onContentSize?: (event: NativeSyntheticEvent<{ height: number }>) => void;
  style?: object;
}

const NativeEkooWidgetView = requireNativeComponent<NativeProps>('EkooWidgetView');
const NativeEkooStickyWidgetView =
  requireNativeComponent<NativeProps>('EkooStickyWidgetView');

function useEventHandler(onEvent?: (event: EkooWidgetEvent) => void) {
  return useCallback(
    (event: NativeSyntheticEvent<EkooWidgetEvent>) => onEvent?.(event.nativeEvent),
    [onEvent],
  );
}

/** The widget in the page. Its height follows the widget's (closed, open, with its transcript). */
export const EkooWidget: React.FC<EkooWidgetProps> = ({
  productId,
  locale,
  variant = 'default',
  options,
  onEvent,
  style,
}) => {
  // Nothing until the widget is drawn: no room left for a product without a review
  const [height, setHeight] = useState(0);
  const handleEvent = useEventHandler(onEvent);
  const handleSize = useCallback(
    (event: NativeSyntheticEvent<{ height: number }>) =>
      setHeight(Math.ceil(event.nativeEvent.height)),
    [],
  );

  return (
    <NativeEkooWidgetView
      productId={productId}
      locale={locale}
      variant={variant}
      options={JSON.stringify(options ?? {})}
      onWidgetEvent={handleEvent}
      onContentSize={handleSize}
      style={[styles.widget, { height }, style]}
    />
  );
};

/**
 * Widget 5.0.0's floating bubble, in a corner of the screen over the app (it reads the `sticky` config). It
 * takes no room where it is placed: put it anywhere in the screen it belongs to, outside a list. It floats while
 * that screen is shown and leaves with it.
 */
export const EkooStickyWidget: React.FC<EkooStickyWidgetProps> = ({
  productId,
  locale,
  variant = 'default',
  options,
  onEvent,
}) => {
  const handleEvent = useEventHandler(onEvent);
  return (
    <NativeEkooStickyWidgetView
      productId={productId}
      locale={locale}
      variant={variant}
      options={JSON.stringify(options ?? {})}
      onWidgetEvent={handleEvent}
      style={styles.sticky}
    />
  );
};

const styles = StyleSheet.create({
  widget: { alignSelf: 'stretch' },
  sticky: { position: 'absolute', width: 0, height: 0 },
});
