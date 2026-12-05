<script lang="ts">
  // Details pane: synopsis, tags, categories and chapters of one library title. Marking read and
  // downloading act on the phone; live download progress and progress from the phone patch the rows.
  import { onDestroy, untrack } from 'svelte'
  import { api } from '../api/client'
  import type { ChapterDto, MangaDetailDto } from '../api/types'
  import { t } from '../i18n'
  import { displayName } from '../library'
  import { downloadChapters, editCategories, markChapters, markRead, removeFromLibrary } from '../state/actions'
  import { app } from '../state/app.svelte'
  import { ui } from '../state/ui.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import KindChip from './KindChip.svelte'

  let { mangaId, enter, onclose }: { mangaId: number; enter: boolean; onclose: () => void } = $props()

  const PAGE = 100
  let detail = $state<MangaDetailDto | null>(null)
  let chapters = $state<ChapterDto[] | null>(null)
  let failed = $state(false)
  let detailBusy = $state(true)
  let chaptersBusy = $state(true)
  let refreshing = $state(false)
  let limit = $state(PAGE)
  let liveCh = $state<number | null>(null)
  let token = 0

  const lm = $derived(app.mangaById.get(mangaId))
  const ro = $derived(app.readOnly ? 'true' : undefined)
  const catNames = $derived((app.library?.categories ?? []).filter((c) => (detail?.categoryIds ?? lm?.categoryIds ?? []).includes(c.id)))
  /** `GET /manga/{id}` may fetch from the source first (seconds): until then, skeletons, never "no synopsis". */
  const synopsisPending = $derived(detailBusy && !detail?.description)
  const chaptersPending = $derived(chaptersBusy && !chapters?.length)
  const head = $derived(detail ?? lm ?? null)

  /** Where "Continue" goes: the phone's next unread chapter, else the first one to read again. */
  const target = $derived.by(() => {
    if (!chapters?.length) return null
    const next = lm?.nextChapterId != null ? chapters.find((c) => c.id === lm.nextChapterId) : chapters.filter((c) => !c.read).sort((a, b) => a.number - b.number)[0]
    if (next) return { ch: next, again: false }
    return { ch: chapters.slice().sort((a, b) => a.number - b.number)[0], again: true }
  })
  const anyRead = $derived(!!chapters?.some((c) => c.read))

  /**
   * Details and chapters load independently, so each part shows as soon as it arrives. The phone
   * fetches an uninitialised title and its chapters from the source on first open, which can take
   * seconds; skeletons stand in meanwhile. `refresh` (the refresh button) refetches both.
   */
  function load(refresh: boolean) {
    const my = ++token
    failed = false
    detailBusy = true
    chaptersBusy = true
    if (refresh) refreshing = true
    const pd = api
      .manga(mangaId, refresh)
      .then((d) => {
        if (my === token) detail = d
      })
      .catch((e) => {
        if (my !== token) return
        if (!detail) failed = true
        app.fail(e)
      })
      .finally(() => my === token && (detailBusy = false))
    const pc = api
      .chapters(mangaId, refresh)
      .then((c) => {
        if (my !== token) return
        chapters = c.chapters
      })
      .catch((e) => {
        if (my !== token) return
        if (!chapters) chapters = []
        app.fail(e)
      })
      .finally(() => my === token && (chaptersBusy = false))
    void Promise.allSettled([pd, pc]).then(() => my === token && (refreshing = false))
  }

  // First load, then again on every change event (manga.changed, chapter.progress, own writes).
  $effect(() => {
    void app.dataRev
    untrack(() => load(false))
  })

  const off = app.onEvent((ev) => {
    if (!chapters) return
    if (ev.type === 'download.progress' && ev.mangaId === mangaId) {
      chapters = chapters.map((c) => (c.id === ev.chapterId ? { ...c, download: ev.state, downloadProgress: ev.progress } : c))
    } else if (ev.type === 'chapter.progress' && ev.mangaId === mangaId && ev.deviceId !== app.session?.deviceId) {
      liveCh = ev.chapterId
      setTimeout(() => liveCh === ev.chapterId && (liveCh = null), 1500)
      const ch = chapters.find((c) => c.id === ev.chapterId)
      if (ch && lm) ui.toast(t.progressToast(lm.title, ch.name, ev.read, ev.page + 1), t.fromPhone)
    }
  })
  onDestroy(off)

  function read(ch: ChapterDto) {
    app.navigate({ name: 'reader', chapterId: ch.id })
  }

  function dlLabel(c: ChapterDto): string {
    switch (c.download) {
      case 'downloaded':
        return t.chapterDownloaded(c.name)
      case 'downloading':
        return t.chapterDownloading(c.name, c.downloadProgress ?? 0)
      case 'queued':
        return t.chapterQueued(c.name)
      case 'error':
        return t.chapterDownloadFailed(c.name)
      default:
        return t.downloadChapter(c.name)
    }
  }

  function onDownload(c: ChapterDto) {
    if (c.download === 'downloaded') ui.showSnack(t.alreadyDownloaded(c.name))
    else if (c.download === 'none' || c.download === 'error') void downloadChapters([c], c.name)
  }

  function onKey(e: KeyboardEvent) {
    if (e.key === 'Escape' && !ui.dialog) {
      e.stopPropagation()
      onclose()
    }
  }
</script>

<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
<aside class="detail" class:enter aria-label={t.detailsOf(lm?.title ?? detail?.title ?? '')} onkeydown={onKey}>
  <div class="d-top"><button class="ibtn" onclick={onclose} aria-label={t.closeDetails}><Icon name="close" /></button></div>
  {#if head}
    <div class="d-head">
      <Cover url={head.coverUrl} title={head.title} seed={head.id} showTitle={false} />
      <div>
        <h3>{head.title}</h3>
        {#if head.author || head.artist}<p>{[head.author, head.artist].filter((x, i, a) => x && a.indexOf(x) === i).join(' · ')}</p>{/if}
        <p style="margin-top:6px"><KindChip kind={detail?.sourceKind} />{head.sourceName}</p>
        <p>
          {t.status[head.status]}{#if chapters && !chaptersPending}&nbsp;· {t.chaptersCount(chapters.length)}{/if}
        </p>
      </div>
    </div>
    <div class="d-act">
      {#if target}
        <button class="tbtn fill" onclick={() => read(target.ch)}>
          {#if target.again}<Icon name="replay" />{t.readAgain}{:else}<Icon name="play_arrow" />{anyRead || target.ch.lastPageRead
              ? t.continueReading(target.ch.name, target.ch.lastPageRead ? target.ch.lastPageRead + 1 : null)
              : t.startReading(target.ch.name)}{/if}
        </button>
      {/if}
      <button class="tbtn out" aria-disabled={ro} onclick={() => markRead([mangaId], true)}><Icon name="done_all" />{t.markAllRead}</button>
      {#if detail?.inLibrary ?? !!lm}
        <button class="ibtn" aria-disabled={ro} onclick={() => removeFromLibrary([mangaId])} aria-label={t.removeFromLibrary} title={t.removeFromLibrary}>
          <Icon name="bookmark_remove" />
        </button>
      {/if}
    </div>
    <div class="d-sec">
      <h4>{t.secCategories}</h4>
      <div class="chips">
        {#each catNames as c (c.id)}<span class="chip on">{displayName(c, t.defaultCategory)}</span>{:else}<span class="chip">{t.noCategory}</span>{/each}
        <button class="chip" aria-disabled={ro} onclick={() => editCategories([mangaId], lm?.categoryIds ?? detail?.categoryIds ?? [])}><Icon name="edit" />{t.edit}</button>
      </div>
    </div>
    <div class="d-sec">
      <h4>{t.secSynopsis}</h4>
      {#if synopsisPending}
        <div role="status" aria-label={t.loading}><span class="skl"></span><span class="skl"></span><span class="skl short"></span></div>
      {:else}
        <p>{detail?.description || t.noSynopsis}</p>
      {/if}
    </div>
    {#if detail?.genres?.length}
      <div class="d-sec">
        <h4>{t.secTags}</h4>
        <div class="chips">{#each detail.genres as g (g)}<span class="chip">{g}</span>{/each}</div>
      </div>
    {/if}
    <div class="d-sec" style="padding-bottom:0">
      <h4>
        {t.secChapters}
        <button class="ibtn" onclick={() => load(true)} aria-label={t.checkNewChapters} title={t.checkNewChapters} disabled={refreshing}>
          <Icon name="refresh" class={refreshing ? 'spin' : ''} />
        </button>
      </h4>
    </div>
    {#if chaptersPending}
      <div class="chl" role="status" aria-label={t.loading}>
        {#each [0, 1, 2, 3] as i (i)}<div class="ch"><div class="cht"><span class="skl"></span><span class="skl short"></span></div></div>{/each}
      </div>
    {:else if chapters && !chapters.length}
      <p class="d-sec">{t.noChapters}</p>
    {:else if chapters}
      <div class="chl">
        {#each chapters.slice(0, limit) as c (c.id)}
          <div class="ch" class:read={c.read} class:prog={!c.read && c.lastPageRead > 0} class:live={liveCh === c.id}>
            <button class="cht" onclick={() => read(c)}>
              <b>{c.name}</b>
              <small>{c.read ? t.chRead : c.lastPageRead > 0 ? t.chPage(c.lastPageRead + 1) : t.chUnread}{c.scanlator ? ` · ${c.scanlator}` : ''}</small>
            </button>
            <button class="ibtn" aria-disabled={ro} onclick={() => markChapters([c], !c.read, c.name)} aria-label={t.markChapter(c.name, !c.read)}>
              <Icon name={c.read ? 'check_circle_fill' : 'radio_button_unchecked'} />
            </button>
            <button class="ibtn" aria-disabled={c.download === 'downloaded' ? undefined : ro} onclick={() => onDownload(c)} aria-label={dlLabel(c)} title={dlLabel(c)}>
              {#if c.download === 'downloaded'}<Icon name="download_done" class="done" />
              {:else if c.download === 'downloading' || c.download === 'queued'}<span class="ring" style:--v={c.downloadProgress ?? 0}></span>
              {:else if c.download === 'error'}<Icon name="error" />
              {:else}<Icon name="download" />{/if}
            </button>
          </div>
        {/each}
      </div>
      {#if chapters.length > limit}
        <button class="tbtn out more" onclick={() => (limit = chapters?.length ?? limit)}>{t.showAllChapters(chapters.length)}</button>
      {/if}
    {/if}
  {:else if failed}
    <div class="empty"><Icon name="cloud_off" /><b>{t.loadFailed}</b><button class="tbtn out" onclick={() => load(false)}><Icon name="refresh" />{t.retry}</button></div>
  {:else}
    <div class="empty" role="status"><Icon name="sync" class="spin" />{t.loading}</div>
  {/if}
</aside>
