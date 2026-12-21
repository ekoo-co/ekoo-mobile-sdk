# Ekoo sample app: React Native

A React Native 0.84 app that shows the widget and the floating bubble of [`@ekoo/react-native-sdk`](../react-native-sdk). The screen has settings for the environment, the widget version and the playback options, and lists the events received.

```bash
npm install

# Android
npm run android

# iOS
cd ios && bundle install && bundle exec pod install && cd ..
npm run ios
```

Everything is in [`App.tsx`](App.tsx). Replace the website and product identifiers of `SAMPLES` with yours.
