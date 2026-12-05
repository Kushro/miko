package eu.kanade.tachiyomi.ui.download

import android.view.View
import androidx.recyclerview.widget.ItemTouchHelper
import eu.davidea.viewholders.FlexibleViewHolder
import eu.kanade.presentation.theme.colorscheme.AndroidViewColorScheme.Companion.setColors
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.DownloadItemBinding
import eu.kanade.tachiyomi.util.view.popupMenu
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancePhase
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR

/**
 * Class used to hold the data of a download.
 * All the elements from the layout file "download_item" are available in this class.
 *
 * @param view the inflated view for this holder.
 * @constructor creates a new download holder.
 */
class DownloadHolder(private val view: View, val adapter: DownloadAdapter) :
    FlexibleViewHolder(view, adapter) {

    private val binding = DownloadItemBinding.bind(view)

    init {
        setDragHandleView(binding.reorder)
        binding.menu.setOnClickListener { it.post { showPopupMenu(it) } }
    }

    private lateinit var download: Download

    /**
     * Binds this holder with the given download.
     *
     * @param download The download to bind.
     */
    fun bind(download: Download) {
        this.download = download
        // Update the chapter name.
        binding.chapterTitle.text = download.chapter.name

        // Update the manga title
        binding.mangaFullTitle.text = download.manga.title

        // Update the progress bar and the number of downloaded pages
        val pages = download.pages
        if (pages == null) {
            binding.downloadProgress.progress = 0
            binding.downloadProgress.max = 1
            // MIKO --> R4.4: "Waiting" / "Paused" instead of an empty label next to a 0 % bar
            showStatus(rowStatus().label(view.context), description = null)
            // MIKO <--
        } else {
            binding.downloadProgress.max = pages.size * 100
            notifyProgress()
            notifyDownloadedPages()
        }
        // KMK -->
        binding.downloadProgress.setColors(adapter.colorScheme)
        // KMK <--
    }

    /**
     * Updates the progress bar of the download.
     */
    fun notifyProgress() {
        val pages = download.pages ?: return
        if (binding.downloadProgress.max == 1) {
            binding.downloadProgress.max = pages.size * 100
        }
        // MIKO: r4 nit, while enhancing the bar follows "Enhancing 13 of 18", not the full download
        if (showEnhanceProgress(DownloadUpscaleProgress.phase(download.chapter.id))) return
        binding.downloadProgress.setProgressCompat(download.totalProgress, true)
    }

    /**
     * Updates the text field of the number of downloaded pages.
     */
    fun notifyDownloadedPages() {
        val pages = download.pages ?: return
        // MIKO --> R2.5: a download enhanced while downloading says which phase it is in
        val phase = DownloadUpscaleProgress.phase(download.chapter.id)
        if (phase != null) {
            showStatus(phase.label(view.context), phase.description(view.context))
            showEnhanceProgress(phase)
            return
        }
        // MIKO <--
        // MIKO --> R4.4: the row's state in words ("Paused · 3 of 16", "Downloading 9 of 16")
        showStatus(rowStatus().label(view.context), description = null)
        // MIKO <--
    }

    // MIKO -->
    /**
     * Batch K (mockup 13): the state follows the chapter name on the second line,
     * "Cap. 329 · Mejorando 4 de 16"; [description] is the spelled-out phase for TalkBack.
     */
    private fun showStatus(status: String, description: String?) {
        binding.chapterTitle.text = downloadRowSubtitle(download.chapter.name, status)
        binding.chapterTitle.contentDescription = description?.let { "${download.chapter.name}. $it" }
    }

    /**
     * r4 nit (V28): in the enhancing phase the bar shows [DownloadEnhancePhase.Enhancing.finished]
     * of its total instead of the finished download. False (bar untouched) in any other phase.
     */
    private fun showEnhanceProgress(phase: DownloadEnhancePhase?): Boolean {
        if (phase !is DownloadEnhancePhase.Enhancing || phase.total <= 0) return false
        val max = binding.downloadProgress.max.coerceAtLeast(1)
        binding.downloadProgress.setProgressCompat(enhanceBarProgress(phase.finished, phase.total, max), true)
        return true
    }

    private fun rowStatus(): DownloadRowStatus = downloadRowStatus(
        state = download.status,
        isQueueRunning = adapter.isQueueRunning,
        downloaded = download.downloadedImages,
        total = download.pages?.size,
    )
    // MIKO <--

    override fun onItemReleased(position: Int) {
        super.onItemReleased(position)
        adapter.downloadItemListener.onItemReleased(position)
        binding.container.isDragged = false
    }

    override fun onActionStateChanged(position: Int, actionState: Int) {
        super.onActionStateChanged(position, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
            binding.container.isDragged = true
        }
    }

    private fun showPopupMenu(view: View) {
        view.popupMenu(
            menuRes = R.menu.download_single,
            initMenu = {
                findItem(R.id.move_to_top).isVisible = bindingAdapterPosition > 1
                findItem(R.id.move_to_bottom).isVisible =
                    bindingAdapterPosition != adapter.itemCount - 1
                // MIKO --> R4.4 (DL-09): the series moves say so ("Move to top" had a twin in Spanish)
                findItem(R.id.move_to_top_series).title =
                    view.context.stringResource(MKMR.strings.download_move_series_to_top)
                findItem(R.id.move_to_bottom_series).title =
                    view.context.stringResource(MKMR.strings.download_move_series_to_bottom)
                // MIKO <--
            },
            onMenuItemClick = {
                adapter.downloadItemListener.onMenuItemClick(bindingAdapterPosition, this)
            },
        )
    }
}
