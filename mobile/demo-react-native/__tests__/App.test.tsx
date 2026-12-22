/**
 * @format
 */

import React from 'react';
import { NativeModules } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';

jest.mock(
  'react-native-safe-area-context',
  () => require('react-native-safe-area-context/jest/mock').default,
);

// The SDK's native module does not exist in Jest
NativeModules.EkooSdkModule = { configure: jest.fn() };
const App = require('../App').default;

test('configures the SDK, then shows the widget', async () => {
  let app!: ReactTestRenderer.ReactTestRenderer;
  await ReactTestRenderer.act(() => {
    app = ReactTestRenderer.create(<App />);
  });

  expect(NativeModules.EkooSdkModule.configure).toHaveBeenCalledWith(
    'production',
    null,
    expect.any(String),
    null,
    'v5',
  );
  const { EkooWidget } = require('@ekoo/react-native-sdk');
  expect(app.root.findByType(EkooWidget).props.productId).toBe('homepage_ekoo_johann');
});
