<script lang="ts">
  // Download queue on the phone: live progress from `download.progress`, pause/resume, cancel
  // (with Undo, which enqueues the same chapters again).
  import { onDestroy, onMount } from 'svelte'
  import { flip } from 'svelte/animate'
  import { prefersReducedMotion } from 'svelte/motion'
  import { api } from '../api/client'
  import { Coalescer } from '../coalesce'
  import type { DownloadItemDto, DownloadQueueResponse } from '../api/types'
  import { t } from '../i18n'
  import { inverseOf } from '../undo'
  import { app } from '../state/app.svelte'
  import Icon from './Icon.svelte'

  let queue = $state<DownloadQueueResponse | null>(null)
  let failed = $state(false)
  let busy = $state(false)
  let token = 0

  const ro = $derived(app.readOnly ? 'true' : undefined)
  const flipMs = $derived(prefersReducedMotion.current ? 0 : 300)

  async function load() {
    const my = ++token
    try {
      const q = await api.downloads()
      if (my !== token) return
      queue = q
      app.queueCount = q.items.length
      failed = false
    } catch (e) {
      if (my !== token) return
      if (!queue) failed = true
      app.fail(e)
    }
  }

  // One queue fetch per burst of events; progress events patch rows without fetching.
  const burst = new Coalescer<'queue'>(() => void load(), 250)
  onMount(() => void load())

  const off = app.onEvent((ev) => {
    if (ev.type === 'download.queue') {
      if (queue) queue.running = ev.running
      burst.add('queue')
    } else if (ev.type === 'download.progress' && queue) {
      const item = queue.items.find((i) => i.chapterId === ev.chapterId)
      if (!item) burst.add('queue')
      else if (ev.state === 'downloaded') queue.items = queue.items.filter((i) => i.chapterId !== ev.chapterId)
      else {
        item.state = ev.state
        item.progress = ev.progress
        if (item.totalPages) item.pagesDownloaded = Math.round((ev.progress / 100) * item.totalPages)
      }
    }
  })
  const offReconnect = app.onReconnect(() => burst.add('queue'))
  onDestroy(() => {
    off()
    offReconnect()
    burst.dispose()
  })

  async function toggleRunning() {
    if (!queue || !app.canWrite()) return
    busy = true
    const pause = queue.running
    try {
      await (pause ? api.pauseDownloads() : api.resumeDownloads())
      queue.running = !pause
      app.markOwnWrite()
    } catch (e) {
      app.fail(e)
    } finally {
      busy = false
      void load()
    }
  }

  async function cancel(items: DownloadItemDto[]) {
    const ids = items.map((i) => i.chapterId)
    const r = await app.write(() => api.cancelDownloads(ids), {
      optimistic: () => queue && (queue.items = queue.items.filter((i) => !ids.includes(i.chapterId))),
      message: () => t.dlCancelled(ids.length),
      inverse: () => inverseOf.cancel(ids),
    })
    if (r === null) void load()
  }

  function stateText(i: DownloadItemDto): string {
    if (i.state === 'downloading') return `${Math.round(i.progress)} %`
    return t.dlState[i.state]
  }
</script>

<div class="dlv">
  <div class="gbar">
    <h2>{t.dlTitle}</h2>
    {#if queue?.items.length}<span class="cnt">· {t.dlCount(queue.items.length)}</span>{/if}
    <span class="sp"></span>
    {#if queue?.items.length}
      <button class="tbtn tonal" aria-disabled={ro} disabled={busy} onclick={toggleRunning}>
        <Icon name={queue.running ? 'pause' : 'play_arrow'} />{queue.running ? t.dlPause : t.dlResume}
      </button>
      <button class="tbtn" aria-disabled={ro} onclick={() => queue && cancel(queue.items)}><Icon name="cancel" />{t.dlCancelAll}</button>
    {/if}
  </div>
  {#if queue?.waitingReason}<div class="banner info dl-wait" role="status"><Icon name="timer" />{queue.waitingReason}</div>{/if}
  <div class="dl-list">
    {#if queue && queue.items.length}
      <p class="vh" role="status">{queue.running ? t.dlRunning : t.dlPaused}</p>
      {#each queue.items as i (i.chapterId)}
        <div class="dl-i" animate:flip={{ duration: flipMs }}>
          <div>
            <b>{i.mangaTitle}</b>
            <small>{i.chapterName}{i.totalPages ? ` · ${t.dlPages(i.pagesDownloaded ?? 0, i.totalPages)}` : ''}</small>
          </div>
          <span class="st" class:err={i.state === 'error'}>{stateText(i)}</span>
          <button class="ibtn" aria-disabled={ro} onclick={() => cancel([i])} aria-label={t.dlCancelItem(i.chapterName, i.mangaTitle)}><Icon name="close" /></button>
          <div
            class="bar"
            role="progressbar"
            aria-label={`${i.mangaTitle} · ${i.chapterName}`}
            aria-valuemin="0"
            aria-valuemax="100"
            aria-valuenow={Math.round(i.progress)}
          >
            <i style:width="{i.progress}%"></i>
          </div>
        </div>
      {/each}
    {:else if queue}
      <div class="empty"><Icon name="download" /><b>{t.dlEmptyTitle}</b><span>{t.dlEmptyBody}</span></div>
    {:else if failed}
      <div class="empty"><Icon name="cloud_off" /><b>{t.loadFailed}</b><button class="tbtn out" onclick={load}><Icon name="refresh" />{t.retry}</button></div>
    {:else}
      <div class="empty" role="status"><Icon name="sync" class="spin" />{t.loading}</div>
    {/if}
  </div>
</div>
