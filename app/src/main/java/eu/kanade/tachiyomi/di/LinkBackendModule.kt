package eu.kanade.tachiyomi.di

import android.app.Application
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar

// MIKO --> Link

/** Registers the app side of Link (backend, pairing store, assets, SaveReadingProgress). Owner: W2. */
class LinkBackendModule(val app: Application) : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
    }
}
// MIKO <--
