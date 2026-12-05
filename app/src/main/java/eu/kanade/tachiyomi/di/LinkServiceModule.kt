package eu.kanade.tachiyomi.di

import android.app.Application
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar

// MIKO --> Link

/** Registers the phone side of Link (the controller that owns the running LinkServer). Owner: W4. */
class LinkServiceModule(val app: Application) : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
    }
}
// MIKO <--
