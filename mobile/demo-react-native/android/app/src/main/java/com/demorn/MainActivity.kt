package com.demorn

import android.os.Bundle
import com.facebook.react.ReactActivity
import com.facebook.react.ReactActivityDelegate
import com.facebook.react.defaults.DefaultNewArchitectureEntryPoint.fabricEnabled
import com.facebook.react.defaults.DefaultReactActivityDelegate

class MainActivity : ReactActivity() {

  /**
   * Returns the name of the main component registered from JavaScript. This is used to schedule
   * rendering of the component.
   */
  override fun getMainComponentName(): String = "DemoRN"

  /**
   * Returns the instance of the [ReactActivityDelegate]. We use [DefaultReactActivityDelegate]
   * which allows you to enable New Architecture with a single boolean flags [fabricEnabled]
   */
  override fun createReactActivityDelegate(): ReactActivityDelegate =
      object : DefaultReactActivityDelegate(this, mainComponentName, fabricEnabled) {
        // The demo's launch overrides (intent extras EKOO_*), as the app's first props
        override fun getLaunchOptions(): Bundle? {
          val extras = intent?.extras ?: return null
          return Bundle().apply {
            extras.keySet().filter { it.startsWith("EKOO_") }.forEach { key ->
              putString(key, extras.get(key)?.toString())
            }
          }
        }
      }
}
