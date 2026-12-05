package eu.kanade.tachiyomi.di

import android.app.Application
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.domain.recommendation.RecommendationPreferences
import eu.kanade.domain.source.enhancement.EnhancementPreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.core.security.PrivacyPreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.core.common.preference.AndroidPreferenceStore
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.storage.AndroidStorageFolderProvider
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.favorites.service.FavoritesPreferences
import tachiyomi.domain.history.service.HistoryPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.domain.updates.service.UpdatesPreferences
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addSingletonFactory
import uy.kohesive.injekt.api.get

class PreferenceModule(val app: Application) : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
        addSingletonFactory<PreferenceStore> {
            AndroidPreferenceStore(app)
        }
        addSingletonFactory {
            NetworkPreferences(
                preferenceStore = get(),
            )
        }
        addSingletonFactory {
            SourcePreferences(get())
        }
        // MIKO -->
        addSingletonFactory {
            EnhancementPreferences(get())
        }
        addSingletonFactory {
            RecommendationPreferences(get())
        }
        // MIKO <--
        addSingletonFactory {
            SecurityPreferences(get())
        }
        addSingletonFactory {
            PrivacyPreferences(get())
        }
        addSingletonFactory {
            LibraryPreferences(get())
        }
        addSingletonFactory {
            UpdatesPreferences(get())
        }
        // KMK -->
        addSingletonFactory {
            HistoryPreferences(get())
        }
        // KMK <--
        // MIKO -->
        addSingletonFactory {
            FavoritesPreferences(get())
        }
        // MIKO <--
        addSingletonFactory {
            ReaderPreferences(get())
        }
        addSingletonFactory {
            TrackPreferences(get())
        }
        addSingletonFactory {
            DownloadPreferences(get())
        }
        addSingletonFactory {
            BackupPreferences(get())
        }
        addSingletonFactory {
            StoragePreferences(
                folderProvider = get<AndroidStorageFolderProvider>(),
                preferenceStore = get(),
            )
        }
        addSingletonFactory {
            UiPreferences(get())
        }
        // MIKO --> annex request 2: navigation styles
        addSingletonFactory {
            NavStylePreferences(get())
        }
        // MIKO <--
        // MIKO --> Link
        addSingletonFactory {
            LinkPreferences(get())
        }
        // MIKO <--
        addSingletonFactory {
            BasePreferences(app, get())
        }
        // AM (CONNECTIONS) -->
        addSingletonFactory { ConnectionsPreferences(get()) }
        // <-- AM (CONNECTIONS)

        addSingletonFactory {
            SyncPreferences(get())
        }
    }
}
