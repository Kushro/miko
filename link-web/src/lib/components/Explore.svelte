<script lang="ts">
  // Explore: one search across the phone's sources, grouped Built-in / Extensions. Results arrive as
  // an NDJSON stream, one line per source in completion order, and each source row fills in as its
  // line arrives. A source behind Cloudflare says so: the check can only be solved on the phone.
  import { onDestroy, onMount, untrack } from 'svelte'
  import { api, isApiError } from '../api/client'
  import type { SearchMangaDto, SourceDto, SourceGroupKind, SourceSearchResultDto, SourcesResponse } from '../api/types'
  import { t } from '../i18n'
  import { effectiveFilter, hasPinned, parseSourceError, scopedGroups, sourcesParam, type SearchFilter } from '../search'
  import { addFromSearch } from '../state/actions'
  import { app } from '../state/app.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import KindChip from './KindChip.svelte'

  type Row =
    | { state: 'load' }
    | { state: 'ok'; manga: SearchMangaDto[]; page: number; hasNextPage: boolean; more: boolean }
    | { state: 'error'; error: string | null; retrying: boolean }
    | { state: 'challenge'; retrying: boolean }

  const RECENT_KEY = 'miko-link-recent'
  const QUERY_KEY = 'miko-link-query'
  const FILTER_KEY = 'miko-link-search-filter'

  let sources = $state<SourcesResponse | null>(null)
  let sourcesFailed = $state(false)
  let input = $state(readSession(QUERY_KEY) ?? '')
  let query = $state('')
  let rows = $state<Record<string, Row>>({})
  let recent = $state<string[]>(readRecent())
  let adding = $state<number | null>(null)
  let controller: AbortController | null = null
  let chosen = $state<SearchFilter | null>(readFilter())
  let inputEl: HTMLInputElement

  const ro = $derived(app.readOnly ? 'true' : undefined)
  const filter = $derived(effectiveFilter(sources, chosen))
  const scoped = $derived(scopedGroups(sources, filter))
  /** With the phone's default scope the web cannot know the set beforehand: rows appear as sources answer. */
  const groups = $derived(
    filter === null && query ? scoped.map((g) => ({ ...g, sources: g.sources.filter((x) => rows[x.id]) })).filter((g) => g.sources.length) : scoped,
  )
  let streaming = $state(false)

  function readFilter(): SearchFilter | null {
    try {
      const v = localStorage.getItem(FILTER_KEY)
      return v === 'pinned' || v === 'all' ? v : null
    } catch {
      return null
    }
  }

  function setFilter(f: SearchFilter) {
    if (f === filter) return
    chosen = f
    try {
      localStorage.setItem(FILTER_KEY, f)
    } catch {
      // ignore
    }
    if (query) run(query, true)
  }

  function readSession(key: string): string | null {
    try {
      return sessionStorage.getItem(key)
    } catch {
      return null
    }
  }

  function readRecent(): string[] {
    try {
      const v = JSON.parse(localStorage.getItem(RECENT_KEY) ?? '[]')
      return Array.isArray(v) ? v.filter((x) => typeof x === 'string').slice(0, 6) : []
    } catch {
      return []
    }
  }

  function remember(q: string) {
    recent = [q, ...recent.filter((x) => x.toLowerCase() !== q.toLowerCase())].slice(0, 6)
    try {
      localStorage.setItem(RECENT_KEY, JSON.stringify(recent))
    } catch {
      // ignore
    }
  }

  async function loadSources() {
    sourcesFailed = false
    try {
      sources = await api.sources()
    } catch (e) {
      sourcesFailed = true
      app.fail(e)
    }
  }

  // The source list is fetched every time Explore opens and again after a reconnection, so a
  // change on the phone (source group, pins, NSFW) never leaves stale rows.
  onMount(() => {
    void loadSources().then(() => input.trim() && run(input))
    inputEl.focus({ preventScroll: true })
  })
  let seenConn = app.connRev
  $effect(() => {
    const rev = app.connRev
    if (rev === seenConn) return
    seenConn = rev
    untrack(() => void loadSources())
  })
  onDestroy(() => controller?.abort())

  function run(text: string, force = false) {
    const q = text.trim()
    try {
      sessionStorage.setItem(QUERY_KEY, q)
    } catch {
      // ignore
    }
    if (!force && q === query && Object.keys(rows).length && !Object.values(rows).some((r) => r.state === 'load')) return
    controller?.abort()
    query = q
    if (!q || !sources) {
      rows = {}
      return
    }
    remember(q)
    const next: Record<string, Row> = {}
    if (filter !== null) for (const g of scoped) for (const s of g.sources) next[s.id] = { state: 'load' }
    rows = next
    const ctrl = new AbortController()
    controller = ctrl
    streaming = true
    api
      .search(q, (r) => !ctrl.signal.aborted && (rows[r.sourceId] = toRow(r)), { signal: ctrl.signal, sources: sourcesParam(sources, filter) })
      .then(() => {
        if (ctrl.signal.aborted) return
        streaming = false
        // A source the stream never answered for: show it as failed rather than loading forever.
        for (const id of Object.keys(rows)) if (rows[id].state === 'load') rows[id] = { state: 'error', error: null, retrying: false }
      })
      .catch((e) => {
        if (ctrl.signal.aborted) return
        streaming = false
        for (const id of Object.keys(rows)) if (rows[id].state === 'load') rows[id] = { state: 'error', error: null, retrying: false }
        app.fail(e)
      })
  }

  function toRow(r: SourceSearchResultDto): Row {
    if (r.status === 'challenge') return { state: 'challenge', retrying: false }
    if (r.status === 'error') return { state: 'error', error: r.error ?? null, retrying: false }
    return { state: 'ok', manga: r.manga ?? [], page: r.page, hasNextPage: !!r.hasNextPage, more: false }
  }

  async function retry(s: SourceDto) {
    const row = rows[s.id]
    const before = row?.state === 'error' ? row.error : null
    if (row && (row.state === 'error' || row.state === 'challenge')) row.retrying = true
    try {
      rows[s.id] = toRow(await api.sourceSearch(s.id, query, 1))
    } catch (e) {
      const code = isApiError(e) ? e.code : null
      // Keep a reason after a failed retry: the new one if the phone sent it, else the previous one.
      const detail = (isApiError(e) && e.body?.message) || before
      rows[s.id] = code === 'challenge_required' ? { state: 'challenge', retrying: false } : { state: 'error', error: detail ?? null, retrying: false }
      if (code !== 'challenge_required' && code !== 'source_error') app.fail(e)
    }
  }

  async function more(s: SourceDto) {
    const row = rows[s.id]
    if (row?.state !== 'ok') return
    row.more = true
    try {
      const r = await api.sourceSearch(s.id, query, row.page + 1)
      const have = new Set(row.manga.map((m) => m.mangaId))
      rows[s.id] = { state: 'ok', manga: [...row.manga, ...(r.manga ?? []).filter((m) => !have.has(m.mangaId))], page: r.page, hasNextPage: !!r.hasNextPage, more: false }
    } catch (e) {
      row.more = false
      app.fail(e)
    }
  }

  async function add(hit: SearchMangaDto, s: SourceDto) {
    adding = hit.mangaId
    try {
      const id = await addFromSearch(hit, s.name)
      if (id !== null) {
        for (const r of Object.values(rows)) if (r.state === 'ok') for (const m of r.manga) if (m.mangaId === hit.mangaId) m.inLibrary = true
      }
    } finally {
      adding = null
    }
  }

  const groupMeta: Record<SourceGroupKind, { title: string; sub: string }> = {
    'built-in': { title: t.groupBuiltIn, sub: t.groupBuiltInSub },
    extensions: { title: t.groupExtensions, sub: t.groupExtensionsSub },
  }

  /** Sources with nothing to show collapse into one line per group, so long lists stay readable. */
  function split(list: SourceDto[]) {
    const shown: SourceDto[] = []
    const empty: string[] = []
    for (const s of list) {
      const r = rows[s.id]
      if (r?.state === 'ok' && !r.manga.length) empty.push(s.name)
      else shown.push(s)
    }
    return { shown, empty }
  }
</script>

<div class="bx">
  <div class="bx-top">
    <form class="search" role="search" onsubmit={(e) => (e.preventDefault(), run(input))}>
      <Icon name="search" />
      <input bind:this={inputEl} bind:value={input} type="search" autocomplete="off" placeholder={t.searchPlaceholder} aria-label={t.searchPlaceholder} />
      <button class="ibtn" type="submit" aria-label={t.search}><Icon name="arrow_forward" /></button>
    </form>
    {#if recent.length}
      <div class="sugg">
        {t.recent}
        {#each recent as r (r)}<button class="chip" type="button" onclick={() => ((input = r), run(r))}>{r}</button>{/each}
      </div>
    {/if}
    {#if sources}
      <div class="sugg" role="group" aria-label={t.sourceFilter}>
        {#if hasPinned(sources)}
          <button class="chip" class:on={filter === 'pinned'} type="button" aria-pressed={filter === 'pinned'} onclick={() => setFilter('pinned')}>
            <Icon name="push_pin" />{t.filterPinned}
          </button>
        {/if}
        <button class="chip" class:on={filter === 'all'} type="button" aria-pressed={filter === 'all'} onclick={() => setFilter('all')}>
          <Icon name="done_all" />{t.filterAll}
        </button>
      </div>
    {/if}
  </div>
  <div class="bx-res" aria-live="polite" aria-busy={Object.values(rows).some((r) => r.state === 'load')}>
    {#if sourcesFailed}
      <div class="empty"><Icon name="cloud_off" /><b>{t.loadFailed}</b><button class="tbtn out" onclick={loadSources}><Icon name="refresh" />{t.retry}</button></div>
    {:else if !query}
      <div class="empty"><Icon name="travel_explore" /><b>{t.searchEmptyTitle}</b><span>{t.searchEmptyBody}</span></div>
    {:else if sources && !groups.length && streaming}
      <div class="empty" role="status"><Icon name="sync" class="spin" />{t.searching}</div>
    {:else if sources && !groups.length}
      <div class="empty"><Icon name="info" /><span>{t.noSources}</span></div>
    {:else if sources}
      {#each groups as g (g.kind)}
        {@const parts = split(g.sources)}
        <h2 class="kindh">{groupMeta[g.kind].title} <small>{groupMeta[g.kind].sub}</small></h2>
        {#each parts.shown as s (s.id)}
          {@const r = rows[s.id] ?? { state: 'load' }}
          <section class="srcrow" aria-label={s.name}>
            <div class="srch">
              <KindChip kind={s.kind} />
              {#if s.iconUrl}<img src={s.iconUrl} alt="" loading="lazy" />{/if}
              {s.name}
              <small>{s.lang.toUpperCase()}{r.state === 'ok' ? ` · ${t.results(r.manga.length)}` : ''}</small>
            </div>
            {#if r.state === 'load'}
              <div class="srclist" role="status" aria-label={t.searchingIn(s.name)}><span class="skel"></span><span class="skel"></span><span class="skel"></span></div>
            {:else if r.state === 'challenge'}
              <div class="srcmsg warn">
                <Icon name="warning" /><span>{t.challenge(s.name)}</span>
                <button class="tbtn" onclick={() => retry(s)} disabled={r.retrying}><Icon name="refresh" class={r.retrying ? 'spin' : ''} />{t.retry}</button>
              </div>
            {:else if r.state === 'error'}
              {@const why = parseSourceError(r.error)}
              <div class="srcmsg">
                <Icon name="error" /><span>{why.kind === 'http' ? t.sourceErrorText.http(s.name, why.status) : t.sourceErrorText[why.kind](s.name)}</span>
                <button class="tbtn" onclick={() => retry(s)} disabled={r.retrying}><Icon name="refresh" class={r.retrying ? 'spin' : ''} />{t.retry}</button>
                {#if why.detail}<details class="why"><summary>{t.details}</summary><code>{why.detail}</code></details>{/if}
              </div>
            {:else}
              <div class="srclist">
                {#each r.manga as m (m.mangaId)}
                  <div class="rc">
                    <span class="cvw">
                      <Cover url={m.coverUrl} title={m.title} seed={m.mangaId} />
                      {#if m.inLibrary}<span class="inlib"><Icon name="check" />{t.inLibrary}</span>{/if}
                    </span>
                    {#if m.inLibrary}
                      <button class="tbtn out" onclick={() => app.openInLibrary(m.mangaId)}>{t.open}</button>
                    {:else}
                      <button class="tbtn tonal" aria-disabled={ro} disabled={adding === m.mangaId} onclick={() => add(m, s)} aria-label={t.addFrom(m.title, s.name)}>
                        <Icon name={adding === m.mangaId ? 'sync' : 'add'} class={adding === m.mangaId ? 'spin' : ''} />{t.add}
                      </button>
                    {/if}
                  </div>
                {/each}
                {#if r.hasNextPage}
                  <div class="rc">
                    <button class="more-card" onclick={() => more(s)} disabled={r.more}>
                      <span><Icon name={r.more ? 'sync' : 'arrow_forward'} class={r.more ? 'spin' : ''} /><br />{t.moreResults}</span>
                    </button>
                  </div>
                {/if}
              </div>
            {/if}
          </section>
        {/each}
        {#if parts.empty.length}<p class="noneline">{t.noResultsIn(parts.empty)}</p>{/if}
      {/each}
    {:else}
      <div class="empty" role="status"><Icon name="sync" class="spin" />{t.loading}</div>
    {/if}
  </div>
</div>
