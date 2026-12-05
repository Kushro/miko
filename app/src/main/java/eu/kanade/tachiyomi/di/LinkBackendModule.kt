package eu.kanade.tachiyomi.di

import android.app.Application
import eu.kanade.domain.link.interactor.SaveReadingProgress
import eu.kanade.tachiyomi.link.backend.AndroidLinkAssetSource
import eu.kanade.tachiyomi.link.backend.AppLinkBackend
import eu.kanade.tachiyomi.link.backend.LinkEvents
import eu.kanade.tachiyomi.link.backend.LinkImageProvider
import eu.kanade.tachiyomi.link.backend.LinkSearch
import eu.kanade.tachiyomi.link.backend.PreferenceLinkPairingStore
import tachiyomi.link.LinkAssetSource
import tachiyomi.link.LinkBackend
import tachiyomi.link.LinkPairingStore
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addFactory
import uy.kohesive.injekt.api.addSingletonFactory
import uy.kohesive.injekt.api.get

// MIKO --> Link

/**
 * Registers the app side of Link (backend, pairing store, assets, SaveReadingProgress). Owner: W2.
 * Everything is lazy: nothing here runs until Link is turned on and the service asks for it.
 */
class LinkBackendModule(val app: Application) : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
        addFactory {
            SaveReadingProgress(
                context = app,
                getChapter = get(),
                getManga = get(),
                getChaptersByMangaId = get(),
                getIncognitoState = get(),
                updateChapter = get(),
                upsertHistory = get(),
                trackChapter = get(),
                getTracks = get(),
                trackerManager = get(),
                downloadManager = get(),
                downloadPreferences = get(),
                libraryPreferences = get(),
                trackPreferences = get(),
                linkPreferences = get(),
            )
        }

        addSingletonFactory<LinkPairingStore> { PreferenceLinkPairingStore(get()) }
        addSingletonFactory<LinkAssetSource> { AndroidLinkAssetSource(app.assets) }

        addSingletonFactory {
            LinkSearch(
                sourceManager = get(),
                sourcePreferences = get(),
                extensionManager = get(),
                networkToLocalManga = get(),
                createSourceCategory = get(),
                renameSourceCategory = get(),
                deleteSourceCategory = get(),
            )
        }
        addSingletonFactory {
            LinkImageProvider(
                context = app,
                sourceManager = get(),
                downloadProvider = get(),
                chapterCache = get(),
                coverCache = get(),
                extensionManager = get(),
                networkHelper = get(),
            )
        }
        addSingletonFactory {
            LinkEvents(
                getLibraryManga = get(),
                getCategories = get(),
                getHistory = get(),
                downloadManager = get(),
                linkPreferences = get(),
                basePreferences = get(),
                libraryPreferences = get(),
                readerPreferences = get(),
                sourcePreferences = get(),
                sourceManager = get(),
            )
        }
        addSingletonFactory<LinkBackend> {
            AppLinkBackend(
                context = app,
                linkPreferences = get(),
                basePreferences = get(),
                libraryPreferences = get(),
                readerPreferences = get(),
                sourcePreferences = get(),
                sourceManager = get(),
                getManga = get(),
                getLibraryManga = get(),
                getCategories = get(),
                getCategoryLibrarySettings = get(),
                reorderCategory = get(),
                getChapter = get(),
                getChaptersByMangaId = get(),
                getMergedChaptersByMangaId = get(),
                updateChapter = get(),
                setReadStatus = get(),
                getDuplicateLibraryManga = get(),
                libraryActions = get(),
                libraryMutations = get(),
                updateManga = get(),
                updateMangaFromRemote = get(),
                migrateMangaUseCase = get(),
                getIncognitoState = get(),
                saveReadingProgress = get(),
                downloadManager = get(),
                coverCache = get(),
                linkSearch = get(),
                images = get(),
                linkEvents = get(),
                addTracks = get(),
            )
        }
    }
}
// MIKO <--
