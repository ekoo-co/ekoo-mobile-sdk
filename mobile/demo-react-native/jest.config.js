module.exports = {
  preset: 'react-native',
  // The SDK is linked from its folder: it takes react and react-native from the app
  modulePaths: ['<rootDir>/node_modules'],
  transformIgnorePatterns: [
    'node_modules/(?!((jest-)?react-native|@react-native(-community)?|react-native-safe-area-context)/)',
  ],
};
