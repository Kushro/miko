package eu.kanade.tachiyomi.di

import android.app.Application
import eu.kanade.tachiyomi.link.service.LinkController
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addSingletonFactory
import uy.kohesive.injekt.api.get

// MIKO --> Link

/** Registers the phone side of Link (the controller that owns the running LinkServer). Owner: W4. */
class LinkServiceModule(val app: Application) : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
        addSingletonFactory { LinkController(app, get()) }
    }
}
// MIKO <--
