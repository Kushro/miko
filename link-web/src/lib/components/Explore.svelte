<script lang="ts">
  // Explore: one search across the phone's sources, grouped Built-in / Extensions. Results arrive as
  // an NDJSON stream, one line per source in completion order; each source row fills in as its line
  // arrives and the slowest sources sort last. The scope (phone default, All, Pinned, a preset, one
  // source or a custom set) is remembered per browser. State lives in `explore` so re-entering keeps
  // the results without searching again.
  import { onMount } from 'svelte'
  import type { SearchMangaDto, SourceDto, SourceGroupKind } from '../api/types'
  import { t } from '../i18n'
  import { arrivalOrder, defaultScopeName, hasPinned, parseSourceError, presets, sameScope, sourcesParam, type Scope } from '../search'
  import { addFromSearch } from '../state/actions'
  import { app } from '../state/app.svelte'
  import { explore } from '../state/explore.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import KindChip from './KindChip.svelte'
  import SourcePicker from './SourcePicker.svelte'

  let adding = $state<number | null>(null)
  let picker = $state<'one' | 'many' | null>(null)
  let inputEl: HTMLInputElement
  let now = $state(Date.now())

  const ro = $derived(app.readOnly ? 'true' : undefined)
  const sources = $derived(explore.sources)
  const scope = $derived(explore.scope)
  const sourceById = $derived(new Map((sources?.groups.flatMap((g) => g.sources) ?? []).map((s) => [s.id, s])))
  const defaultName = $derived(defaultScopeName(sources, { pinned: t.filterPinned, all: t.scopeAll }))
  /** Rows of the last search, grouped like the phone, answered sources first by arrival. */
  const groups = $derived(
    (sources?.groups ?? [])
      .map((g) => ({ kind: g.kind, sources: arrivalOrder(g.sources.filter((s) => explore.rows[s.id]), explore.arrival) }))
      .filter((g) => g.sources.length),
  )
  const total = $derived(sourcesParam(sources, explore.searchedScope)?.length ?? null)
  const answered = $derived(Object.values(explore.rows).filter((r) => r.state !== 'load' && r.state !== 'cancelled').length)
  const elapsed = $derived((explore.streaming ? now : explore.finishedAt || now) - explore.startedAt)

  onMount(() => {
    void explore.ensureSources()
    inputEl.focus({ preventScroll: true })
  })

  // A clock for the "N s" counter, only while a search runs.
  $effect(() => {
    if (!explore.streaming) return
    const timer = setInterval(() => (now = Date.now()), 200)
    return () => clearInterval(timer)
  })

  function onKey(e: KeyboardEvent) {
    if (e.key === 'Escape' && explore.streaming && !picker) {
      e.preventDefault()
      explore.cancel()
    }
  }

  function choose(s: Scope) {
    explore.setScope(s)
  }

  async function add(hit: SearchMangaDto, s: SourceDto) {
    adding = hit.mangaId
    try {
      const id = await addFromSearch(hit, s.name)
      if (id !== null) explore.markInLibrary(hit.mangaId)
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
      const r = explore.rows[s.id]
      if (r?.state === 'ok' && !r.manga.length) empty.push(s.name)
      else shown.push(s)
    }
    return { shown, empty }
  }
</script>

<svelte:window onkeydown={onKey} />

<div class="bx">
  <div class="bx-top">
    <form class="search" role="search" onsubmit={(e) => (e.preventDefault(), explore.run(explore.input, true))}>
      <Icon name="search" />
      <input bind:this={inputEl} bind:value={explore.input} type="search" autocomplete="off" placeholder={t.searchPlaceholder} aria-label={t.searchPlaceholder} />
      {#if explore.streaming}
        <button class="ibtn" type="button" onclick={() => explore.cancel()} aria-label={t.cancelSearch} title={t.cancelSearch}><Icon name="close" /></button>
      {:else}
        <button class="ibtn" type="submit" aria-label={t.search}><Icon name="arrow_forward" /></button>
      {/if}
    </form>
    {#if explore.recent.length}
      <div class="sugg">
        {t.recent}
        {#each explore.recent as r (r)}<button class="chip" type="button" onclick={() => ((explore.input = r), explore.run(r, true))}>{r}</button>{/each}
      </div>
    {/if}
    {#if sources}
      <div class="sugg scopes" role="group" aria-label={t.scopeLabel}>
        <span class="lbl" aria-hidden="true">{t.scopeLabel}</span>
        <button class="chip" class:on={scope.kind === 'default'} type="button" aria-pressed={scope.kind === 'default'} onclick={() => choose({ kind: 'default' })}>
          <Icon name="smartphone" />{t.scopeDefault(defaultName)}
        </button>
        <button class="chip" class:on={scope.kind === 'all'} type="button" aria-pressed={scope.kind === 'all'} onclick={() => choose({ kind: 'all' })}>
          <Icon name="done_all" />{t.scopeAll}
        </button>
        {#if hasPinned(sources)}
          <button class="chip" class:on={scope.kind === 'pinned'} type="button" aria-pressed={scope.kind === 'pinned'} onclick={() => choose({ kind: 'pinned' })}>
            <Icon name="push_pin" />{t.filterPinned}
          </button>
        {/if}
        {#each presets(sources) as p (p.name)}
          <button
            class="chip"
            class:on={scope.kind === 'preset' && scope.name === p.name}
            type="button"
            aria-pressed={scope.kind === 'preset' && scope.name === p.name}
            onclick={() => choose({ kind: 'preset', name: p.name })}
          >
            <Icon name="label" />{p.name}
          </button>
        {/each}
        {#if scope.kind === 'source'}
          <button class="chip on" type="button" aria-pressed="true" aria-haspopup="dialog" onclick={() => (picker = 'one')}>
            <Icon name="search" />{sourceById.get(scope.id)?.name ?? ''}
          </button>
        {:else}
          <button class="chip" type="button" aria-haspopup="dialog" onclick={() => (picker = 'one')}><Icon name="search" />{t.scopeOne}</button>
        {/if}
        {#if scope.kind === 'custom'}
          <button class="chip on" type="button" aria-pressed="true" aria-haspopup="dialog" onclick={() => (picker = 'many')}>
            <Icon name="select_all" />{t.scopeCustom(scope.ids.length)}
          </button>
        {/if}
        <button class="chip" type="button" aria-haspopup="dialog" onclick={() => (picker = 'many')}><Icon name="edit" />{t.scopeMany}</button>
      </div>
    {/if}
  </div>
  <div class="bx-res" aria-busy={explore.streaming}>
    {#if explore.query && (explore.streaming || explore.cancelled || explore.finishedAt)}
      <div class="sstat" role="status">
        {#if explore.streaming}<Icon name="sync" class="spin" />{:else if explore.cancelled}<Icon name="cancel" />{:else}<Icon name="check" />{/if}
        <span>{explore.cancelled ? t.searchCancelled : t.searchProgress(answered, total)} · {t.seconds(Math.max(0, elapsed))}</span>
        {#if explore.streaming}<button class="tbtn" onclick={() => explore.cancel()}>{t.cancelSearch}</button>{/if}
        {#if !sameScope(explore.searchedScope, scope) && !explore.streaming}
          <button class="tbtn" onclick={() => explore.run(explore.query, true)}><Icon name="refresh" />{t.search}</button>
        {/if}
      </div>
    {/if}
    {#if explore.sourcesFailed}
      <div class="empty"><Icon name="cloud_off" /><b>{t.loadFailed}</b><button class="tbtn out" onclick={() => explore.loadSources()}><Icon name="refresh" />{t.retry}</button></div>
    {:else if !explore.query}
      <div class="empty"><Icon name="travel_explore" /><b>{t.searchEmptyTitle}</b><span>{t.searchEmptyBody}</span></div>
    {:else if sources && !groups.length && explore.streaming}
      <div class="empty" role="status"><Icon name="sync" class="spin" />{t.searching}</div>
    {:else if sources && !groups.length}
      <div class="empty"><Icon name="info" /><span>{explore.cancelled ? t.searchCancelled : t.noSources}</span></div>
    {:else if sources}
      {#each groups as g (g.kind)}
        {@const parts = split(g.sources)}
        <h2 class="kindh">{groupMeta[g.kind].title} <small>{groupMeta[g.kind].sub}</small></h2>
        {#each parts.shown as s (s.id)}
          {@const r = explore.rows[s.id] ?? { state: 'load' }}
          <section class="srcrow" aria-label={s.name}>
            <div class="srch">
              <KindChip kind={s.kind} />
              {#if s.iconUrl}<img src={s.iconUrl} alt="" loading="lazy" />{/if}
              {s.name}
              <small>
                {s.lang.toUpperCase()}{#if r.state === 'ok'}&nbsp;· {t.results(r.manga.length)}{/if}{#if (r.state === 'ok' || r.state === 'error' || r.state === 'challenge') && r.elapsedMs != null}&nbsp;· {t.seconds(r.elapsedMs)}{/if}
              </small>
              {#if r.state === 'load'}<span class="srcspin" role="status" aria-label={t.searchingIn(s.name)}><Icon name="sync" class="spin" /></span>{/if}
            </div>
            {#if r.state === 'load'}
              <div class="srclist" aria-hidden="true"><span class="skel"></span><span class="skel"></span><span class="skel"></span></div>
            {:else if r.state === 'cancelled'}
              <div class="srcmsg">
                <Icon name="cancel" /><span>{t.rowCancelled}</span>
                <button class="tbtn" onclick={() => explore.retry(s.id)}><Icon name="refresh" />{t.retry}</button>
              </div>
            {:else if r.state === 'challenge'}
              <div class="srcmsg warn">
                <Icon name="warning" /><span>{t.challenge(s.name)}</span>
                <button class="tbtn" onclick={() => explore.retry(s.id)} disabled={r.retrying}><Icon name="refresh" class={r.retrying ? 'spin' : ''} />{t.retry}</button>
              </div>
            {:else if r.state === 'error'}
              {@const why = parseSourceError(r.error)}
              <div class="srcmsg" class:warn={why.kind === 'timeout'}>
                <Icon name={why.kind === 'timeout' ? 'timer' : 'error'} /><span>{why.kind === 'http' ? t.sourceErrorText.http(s.name, why.status) : t.sourceErrorText[why.kind](s.name)}</span>
                <button class="tbtn" onclick={() => explore.retry(s.id)} disabled={r.retrying}><Icon name="refresh" class={r.retrying ? 'spin' : ''} />{t.retry}</button>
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
                    <button class="more-card" onclick={() => explore.more(s.id)} disabled={r.more}>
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

{#if picker && sources}
  <SourcePicker mode={picker} {sources} {scope} onclose={() => (picker = null)} onapply={(s) => ((picker = null), choose(s))} />
{/if}
