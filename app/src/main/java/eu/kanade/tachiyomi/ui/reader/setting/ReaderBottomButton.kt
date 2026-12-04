package eu.kanade.tachiyomi.ui.reader.setting

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR

enum class ReaderBottomButton(val value: String, val stringRes: StringResource) {
    ViewChapters("vc", MR.strings.action_view_chapters),
    WebView("wb", MR.strings.action_open_in_web_view),
    Browser("br", MR.strings.action_open_in_browser),
    Share("sh", MR.strings.action_share),
    ReadingMode("rm", MR.strings.viewer),
    Rotation("rot", MR.strings.rotation_type),
    CropBordersPager("cbp", SYMR.strings.pref_crop_borders_pager),
    CropBordersContinuesVertical("cbc", SYMR.strings.pref_crop_borders_continuous_vertical),
    CropBordersWebtoon("cbw", SYMR.strings.pref_crop_borders_webtoon),
    PageLayout("pl", SYMR.strings.page_layout),

    // MIKO --> F-15: the image-enhancement button. Its visibility is stored apart, shown by
    // default (see ReaderBottomButtonsPreference), so it is not in BUTTONS_DEFAULTS.
    ImageEnhancement("ie", MKMR.strings.reader_image_enhancement),
    // MIKO <--
    ;

    fun isIn(buttons: Collection<String>) = value in buttons

    companion object {
        val BUTTONS_DEFAULTS = setOf(
            ViewChapters,
            WebView,
            CropBordersPager,
            CropBordersContinuesVertical,
            PageLayout,
        ).map { it.value }.toSet()
    }
}

// MIKO --> Batch K (mockup 07): "Chapters · Web · Enhance · Settings" for installs that never
// customised "Bottom buttons" (enhancement and settings are added apart); a saved set is kept.
val MIKO_READER_BUTTONS_DEFAULTS = setOf(
    ReaderBottomButton.ViewChapters,
    ReaderBottomButton.WebView,
).map { it.value }.toSet()
// MIKO <--
