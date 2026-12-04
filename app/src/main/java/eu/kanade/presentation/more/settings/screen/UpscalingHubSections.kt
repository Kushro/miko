package eu.kanade.presentation.more.settings.screen

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import tachiyomi.i18n.miko.MKMR

/**
 * MIKO — R3.4: the sections of "Image enhancement" ([UpscalingHubScreen]) as data, so the settings
 * search can index the controls inside them and open the screen scrolled to the right one.
 *
 * [key] is the `LazyColumn` item key the screen uses for the section.
 */
enum class UpscalingHubSection(val key: String, val titleRes: StringResource) {
    STATUS("status", MKMR.strings.upscale_setup_status),
    MODE("mode", MKMR.strings.upscale_setup_mode),
    SERVER("server", MKMR.strings.upscale_setup_server),
    SENDING("sending", MKMR.strings.reader_remote_strategy),
    LOCAL("local", MKMR.strings.reader_enhancement_live),
    READING("reading", MKMR.strings.upscale_setup_while_reading),
    DOWNLOAD("download", MKMR.strings.upscale_setup_on_download),
    STORAGE("storage", MKMR.strings.upscale_setup_storage),
    HISTORY("history", MKMR.strings.upscale_progress_tab_history),
    DIAGNOSTICS("diagnostics", MKMR.strings.upscale_setup_diagnostics),
    ;

    companion object {
        fun fromKey(key: String?): UpscalingHubSection? = entries.firstOrNull { it.key == key }
    }
}

object UpscalingHubSections {

    /** The sections the screen draws for [mode], top to bottom (proposal §2.4.5). */
    fun visible(mode: Int): List<UpscalingHubSection> = buildList {
        add(UpscalingHubSection.STATUS)
        add(UpscalingHubSection.MODE)
        when (mode) {
            EnhancementMode.REMOTE -> {
                add(UpscalingHubSection.SERVER)
                add(UpscalingHubSection.SENDING)
            }
            EnhancementMode.LOCAL -> add(UpscalingHubSection.LOCAL)
        }
        if (mode != EnhancementMode.NONE) {
            add(UpscalingHubSection.READING)
            add(UpscalingHubSection.DOWNLOAD)
        }
        add(UpscalingHubSection.STORAGE)
        add(UpscalingHubSection.HISTORY)
        add(UpscalingHubSection.DIAGNOSTICS)
    }

    /**
     * Index of the item to scroll to for [section]. A section the current mode hides (the server
     * fields while enhancement is off) lands on the mode control, which is where it is turned on.
     */
    fun scrollIndex(section: UpscalingHubSection, mode: Int): Int {
        val sections = visible(mode)
        return sections.indexOf(section).takeIf { it >= 0 } ?: sections.indexOf(UpscalingHubSection.MODE)
    }

    /**
     * Labels of the controls inside each section, for the settings search. Section titles are
     * indexed on their own, so a label that is also a title ("On this device" is an option of the
     * mode control and the title of its section) is not repeated here.
     */
    val searchLabels: List<Pair<StringResource, UpscalingHubSection>> = listOf(
        MKMR.strings.upscale_setup_test to UpscalingHubSection.STATUS,
        MKMR.strings.upscale_setup_view_progress to UpscalingHubSection.STATUS,
        MKMR.strings.reader_enhancement_none to UpscalingHubSection.MODE,
        MKMR.strings.reader_enhancement_remote to UpscalingHubSection.MODE,
        MKMR.strings.upscale_setup_address to UpscalingHubSection.SERVER,
        MKMR.strings.upscale_setup_port to UpscalingHubSection.SERVER,
        MKMR.strings.upscale_setup_save_test to UpscalingHubSection.SERVER,
        MKMR.strings.upscale_setup_send_what to UpscalingHubSection.SENDING,
        MKMR.strings.upscale_setup_send_how to UpscalingHubSection.SENDING,
        MKMR.strings.reader_model to UpscalingHubSection.LOCAL,
        MKMR.strings.reader_denoise_level to UpscalingHubSection.LOCAL,
        MKMR.strings.reader_scale_factor to UpscalingHubSection.LOCAL,
        MKMR.strings.reader_gpu_performance_mode to UpscalingHubSection.LOCAL,
        MKMR.strings.reader_target_resolution to UpscalingHubSection.LOCAL,
        MKMR.strings.upscaling_overlay_settings to UpscalingHubSection.READING,
        MKMR.strings.upscaling_overlay_type to UpscalingHubSection.READING,
        MKMR.strings.upscaling_overlay_position to UpscalingHubSection.READING,
        MKMR.strings.upscaling_overlay_opacity to UpscalingHubSection.READING,
        MKMR.strings.pref_show_upscale_notch to UpscalingHubSection.READING,
        MKMR.strings.reader_enhance_on_download to UpscalingHubSection.DOWNLOAD,
        MKMR.strings.upscaling_hub_cache_limit to UpscalingHubSection.STORAGE,
        MKMR.strings.upscaling_hub_clear_cache to UpscalingHubSection.STORAGE,
        MKMR.strings.upscale_stats_open_history to UpscalingHubSection.HISTORY,
        MKMR.strings.upscaling_hub_test_upscale to UpscalingHubSection.DIAGNOSTICS,
    )
}
