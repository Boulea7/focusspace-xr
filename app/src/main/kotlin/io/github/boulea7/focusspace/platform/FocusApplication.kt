package io.github.boulea7.focusspace.platform

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.github.boulea7.focusspace.mainApp
import io.github.boulea7.focusspace.state.FocusController
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * FocusSpace process entry (SPEC §5.2.1 / §6). Creates the single process-level
 * [FocusController] (StateFlow state, 200 ms main tick, IO log writer, audio
 * players) before building the Spatial window graph. Activity lifecycle
 * callbacks force the coalesced log to disk on stop and pause the soundscape;
 * returning to the foreground while a block runs restores the mix.
 *
 * No Activity reference is held by the singleton; no permissions are requested.
 */
class FocusApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val controller = FocusController.start(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                controller.onActivityStarted()
            }

            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}

            override fun onActivityStopped(activity: Activity) {
                controller.onActivityStopped()
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        launch(::mainApp)
    }
}
