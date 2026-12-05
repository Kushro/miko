<script lang="ts">
  // Library: categories | grid | details. Click opens, the corner check / Ctrl+click / Shift+click /
  // rubber band select. Titles are dragged onto a category (or "Move to…", M), categories are
  // dragged or moved with Alt+↑/↓. Titles are never reordered: their order is the phone's.
  import { tick } from 'svelte'
  import { flip } from 'svelte/animate'
  import { prefersReducedMotion } from 'svelte/motion'
  import { lang, t } from '../i18n'
  import { categoryName, commonCategories, displayName, idsIn, isAlphabetical, userCategories, type CatKey } from '../library'
  import {
    bandSelect,
    clipRect,
    countColumns,
    gridStep,
    prune,
    rectFromPoints,
    sameSet,
    shiftClick,
    toggle,
    type Rect,
  } from '../selection'
  import { editCategories, markRead, moveTo, removeFromLibrary, reorderCategory } from '../state/actions'
  import { app, viewTransition } from '../state/app.svelte'
  import { ui } from '../state/ui.svelte'
  import Cover from './Cover.svelte'
  import Detail from './Detail.svelte'
  import Icon from './Icon.svelte'

  const CAT_KEY = 'miko-link-cat'
  function loadCat(): CatKey {
    try {
      const v = sessionStorage.getItem(CAT_KEY)
      return v && v !== 'all' && !Number.isNaN(Number(v)) ? Number(v) : 'all'
    } catch {
      return 'all'
    }
  }

  let cat = $state<CatKey>(loadCat())
  let sel = $state<Set<number>>(new Set())
  let anchor = $state<number | null>(null)
  let focus = $state<number | null>(null)
  let detailId = $state<number | null>(null)
  let detailEnter = $state(false)
  let flashId = $state<number | null>(null)
  let bumpCat = $state<number | null>(null)
  let menu = $state<{ left: number; top: number; ids: number[]; returnTo: HTMLElement | null } | null>(null)

  let gridEl = $state<HTMLDivElement>()
  let scrollEl = $state<HTMLDivElement>()
  let catsEl = $state<HTMLElement>()
  let menuEl = $state<HTMLDivElement>()

  const lib = $derived(app.library)
  const ids = $derived(lib ? idsIn(lib, cat).filter((id) => app.mangaById.has(id)) : [])
  const shown = $derived(ids.map((id) => app.mangaById.get(id)!))
  const cats = $derived(lib?.categories ?? [])
  const userCats = $derived(lib ? userCategories(lib) : [])
  const catLabel = $derived(categoryName(lib, cat, t.all, t.defaultCategory))
  const ro = $derived(app.readOnly ? 'true' : undefined)
  const tabStop = $derived(focus !== null && ids.includes(focus) ? focus : (ids[0] ?? null))
  const alpha = $derived(isAlphabetical(shown.map((m) => m.title), lang))
  const flipMs = $derived(prefersReducedMotion.current ? 0 : 340)

  // Category gone (deleted, hidden) → "All". Selection and detail follow what is still shown.
  $effect(() => {
    if (lib && cat !== 'all' && !cats.some((c) => c.id === cat)) cat = 'all'
  })
  $effect(() => {
    try {
      sessionStorage.setItem(CAT_KEY, String(cat))
    } catch {
      // ignore
    }
  })
  $effect(() => {
    const next = prune(sel, ids)
    if (!sameSet(next, sel)) sel = next
  })
  $effect(() => {
    if (lib && detailId !== null && !app.mangaById.has(detailId) && app.pendingDetail !== detailId) detailId = null
  })
  // "Open" from Explore, the duplicate dialog or the reader's exit.
  $effect(() => {
    const id = app.pendingDetail
    if (id === null || !lib || !app.mangaById.has(id)) return
    app.pendingDetail = null
    if (!ids.includes(id)) {
      const m = app.mangaById.get(id)
      cat = m?.categoryIds.find((c) => cats.some((x) => x.id === c)) ?? 'all'
    }
    detailEnter = detailId === null
    detailId = id
    focus = anchor = id
    flash(id)
  })

  async function flash(id: number) {
    flashId = id
    await tick()
    const el = cardEl(id)
    el?.scrollIntoView({ block: 'nearest' })
    el?.focus({ preventScroll: true })
    setTimeout(() => flashId === id && (flashId = null), 1300)
  }

  function cardEl(id: number): HTMLElement | null {
    return gridEl?.querySelector<HTMLElement>(`.card[data-id="${id}"]`) ?? null
  }

  function selectedInOrder(): number[] {
    return ids.filter((id) => sel.has(id))
  }

  function setCat(c: CatKey) {
    if (c === cat) return
    viewTransition(() => {
      cat = c
      sel = new Set()
      focus = null
    })
  }

  function openDetail(id: number) {
    detailEnter = detailId === null
    detailId = id
  }

  function closeDetail() {
    const id = detailId
    detailId = null
    if (id !== null) tick().then(() => cardEl(id)?.focus({ preventScroll: true }))
  }

  function focusCard(id: number) {
    focus = id
    tick().then(() => {
      const el = cardEl(id)
      el?.focus({ preventScroll: true })
      el?.scrollIntoView({ block: 'nearest' })
    })
  }

  // ---- clicks ----

  let suppressClick = false

  function onCardClick(e: MouseEvent, id: number) {
    if (suppressClick) return
    if (e.ctrlKey || e.metaKey) {
      sel = toggle(sel, id)
      anchor = focus = id
    } else if (e.shiftKey) {
      const r = shiftClick(ids, sel, anchor, focus, id)
      sel = r.sel
      anchor = r.anchor
      focus = id
    } else {
      sel = new Set()
      anchor = focus = id
      openDetail(id)
    }
  }

  function onCheck(e: MouseEvent, id: number) {
    e.stopPropagation()
    sel = toggle(sel, id)
    anchor = focus = id
  }

  function onScrollClick(e: MouseEvent) {
    if (suppressClick) return
    if (!(e.target as HTMLElement).closest('.card') && sel.size) sel = new Set()
  }

  // ---- bulk actions ----

  function openMoveMenu(anchorEl: HTMLElement, returnTo: HTMLElement | null = anchorEl) {
    if (!app.canWrite()) return
    const list = selectedInOrder()
    if (!list.length) return
    const r = anchorEl.getBoundingClientRect()
    menu = { left: Math.max(8, Math.min(r.left, innerWidth - 248)), top: Math.min(r.bottom + 4, innerHeight - 120), ids: list, returnTo }
    tick().then(() => menuEl?.querySelector<HTMLElement>('button')?.focus({ preventScroll: true }))
  }

  function closeMenu(refocus = true) {
    const back = menu?.returnTo
    menu = null
    if (refocus && back?.isConnected) back.focus({ preventScroll: true })
  }

  async function menuMove(to: number) {
    const list = menu?.ids ?? []
    closeMenu()
    await doMove(list, to)
  }

  async function doMove(list: number[], to: number) {
    if (await moveTo(list, cat, to)) {
      sel = new Set()
      bumpCat = to
      setTimeout(() => bumpCat === to && (bumpCat = null), 450)
    }
  }

  function menuKey(e: KeyboardEvent) {
    const items = [...(menuEl?.querySelectorAll<HTMLElement>('button') ?? [])]
    const i = items.indexOf(document.activeElement as HTMLElement)
    if (e.key === 'Escape') closeMenu()
    else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') items[(i + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length]?.focus()
    else if (e.key === 'Home') items[0]?.focus()
    else if (e.key === 'End') items[items.length - 1]?.focus()
    else if (e.key === 'Tab') closeMenu(false)
    else return
    if (e.key !== 'Tab') e.preventDefault()
    e.stopPropagation()
  }

  function bulkCategories() {
    if (!lib) return
    const list = selectedInOrder()
    editCategories(list, commonCategories(lib, list)).then(() => (sel = new Set()))
  }

  async function bulkRead(read: boolean) {
    const list = selectedInOrder()
    if ((await markRead(list, read)) !== null) sel = new Set()
  }

  async function bulkRemove() {
    const list = selectedInOrder()
    if ((await removeFromLibrary(list)) !== null) sel = new Set()
  }

  // ---- pointer: drag titles, drag categories, rubber band ----

  type Drag =
    | { type: 'cards'; id: number; x: number; y: number; on: boolean; ids: number[]; drop: number | null; label: string }
    | { type: 'cat'; id: number; x: number; y: number; on: boolean; at: number | null; insY: number | null }
    | { type: 'band'; x: number; y: number; on: boolean; base: Set<number>; rect: Rect | null }

  let drag = $state<Drag | null>(null)
  let pointer = $state({ x: 0, y: 0 })

  const narrow = typeof matchMedia === 'function' ? matchMedia('(max-width: 899px)') : null

  function onPointerDown(e: PointerEvent) {
    if (e.button !== 0 || e.pointerType === 'touch' || ui.dialog || menu) return
    const target = e.target as HTMLElement
    if (target.closest('.ck, .gbar, .hint, .detail')) return
    const card = target.closest<HTMLElement>('.grid .card')
    const catBtn = target.closest<HTMLElement>('.cat')
    if (card) drag = { type: 'cards', id: Number(card.dataset.id), x: e.clientX, y: e.clientY, on: false, ids: [], drop: null, label: '' }
    else if (catBtn && !catBtn.dataset.sys && !narrow?.matches)
      drag = { type: 'cat', id: Number(catBtn.dataset.cat), x: e.clientX, y: e.clientY, on: false, at: null, insY: null }
    else if (scrollEl && target.closest('.gscroll') && e.clientX < scrollEl.getBoundingClientRect().left + scrollEl.clientWidth) {
      drag = { type: 'band', x: e.clientX, y: e.clientY, on: false, base: e.ctrlKey || e.metaKey || e.shiftKey ? new Set(sel) : new Set(), rect: null }
      e.preventDefault()
    }
  }

  function onPointerMove(e: PointerEvent) {
    const d = drag
    if (!d) return
    pointer = { x: e.clientX, y: e.clientY }
    if (!d.on) {
      if (Math.hypot(e.clientX - d.x, e.clientY - d.y) < 6) return
      if (d.type !== 'band' && !app.canWrite()) {
        drag = null
        return
      }
      d.on = true
      if (d.type === 'cards') {
        if (!sel.has(d.id)) {
          sel = new Set([d.id])
          anchor = focus = d.id
        }
        d.ids = selectedInOrder()
      }
      document.documentElement.classList.add('is-dragging')
    }
    if (d.type === 'band') {
      if (!scrollEl) return
      const sr = scrollEl.getBoundingClientRect()
      const rect = clipRect(rectFromPoints(d.x, d.y, e.clientX, e.clientY), sr)
      d.rect = rect
      const items = [...(gridEl?.querySelectorAll<HTMLElement>('.card') ?? [])].map((el) => ({ id: Number(el.dataset.id), rect: el.getBoundingClientRect() }))
      const hit = bandSelect(items, rect, d.base)
      if (!sameSet(hit, sel)) sel = hit
      return
    }
    const el = document.elementFromPoint(e.clientX, e.clientY) as HTMLElement | null
    if (d.type === 'cards') {
      const c = el?.closest<HTMLElement>('.cat')
      const to = c && !c.dataset.sys ? Number(c.dataset.cat) : null
      d.drop = to !== null && to !== cat ? to : null
      d.label = d.drop === null ? '' : (cat === 'all' ? t.dragAdd : t.dragMove)(categoryName(lib, d.drop, t.all, t.defaultCategory))
    } else if (catsEl) {
      const rows = [...catsEl.querySelectorAll<HTMLElement>('.cat:not([data-sys])')]
      if (!rows.length) return
      let at = rows.length
      for (let i = 0; i < rows.length; i++) {
        const k = rows[i].getBoundingClientRect()
        if (e.clientY < k.top + k.height / 2) {
          at = i
          break
        }
      }
      const box = catsEl.getBoundingClientRect()
      const ref = rows[Math.min(at, rows.length - 1)].getBoundingClientRect()
      d.at = at
      d.insY = (at < rows.length ? ref.top : ref.bottom) - box.top + catsEl.scrollTop - 1
    }
  }

  function endDrag() {
    document.documentElement.classList.remove('is-dragging')
    drag = null
  }

  function onPointerUp() {
    const d = drag
    if (!d) return
    endDrag()
    if (!d.on) return
    suppressClick = true
    setTimeout(() => (suppressClick = false), 0)
    if (d.type === 'cards' && d.drop !== null) void doMove(d.ids, d.drop)
    else if (d.type === 'cat' && d.at !== null) {
      const i = userCats.findIndex((c) => c.id === d.id)
      void reorderCategory(d.id, d.at > i ? d.at - 1 : d.at)
    }
  }

  // ---- keyboard ----

  function onKeyDown(e: KeyboardEvent) {
    if (ui.dialog || menu) return
    const target = e.target as HTMLElement
    if (target.matches('input, textarea')) return
    const k = e.key
    const mod = e.ctrlKey || e.metaKey

    const catBtn = target.closest<HTMLElement>('.cat')
    if (catBtn) {
      const vertical = !narrow?.matches
      const prev = vertical ? 'ArrowUp' : 'ArrowLeft'
      const next = vertical ? 'ArrowDown' : 'ArrowRight'
      if (k !== prev && k !== next) return
      e.preventDefault()
      if (e.altKey) {
        if (catBtn.dataset.sys) return
        const id = Number(catBtn.dataset.cat)
        const i = userCats.findIndex((c) => c.id === id)
        // The keyed flip re-inserts the row that moves down, which drops focus: put it back.
        const refocus = () => tick().then(() => catsEl?.querySelector<HTMLElement>(`.cat[data-cat="${id}"]`)?.focus({ preventScroll: true }))
        void reorderCategory(id, i + (k === next ? 1 : -1)).then(refocus)
        void refocus()
      } else {
        const all = [...(catsEl?.querySelectorAll<HTMLElement>('.cat') ?? [])]
        const i = all.indexOf(catBtn)
        all[Math.max(0, Math.min(all.length - 1, i + (k === next ? 1 : -1)))]?.focus()
      }
      return
    }

    const card = target.closest<HTMLElement>('.grid .card')
    if (!card) {
      if (k === 'Escape' && sel.size) sel = new Set()
      return
    }
    const id = Number(card.dataset.id)
    const i = ids.indexOf(id)
    const cols = countColumns([...(gridEl?.querySelectorAll<HTMLElement>('.card') ?? [])].map((el) => el.offsetTop))
    const step = gridStep(k, i, cols, ids.length)
    if (step !== null) {
      const to = ids[step]
      if (e.shiftKey) {
        const from = sel.size && anchor !== null && ids.includes(anchor) ? anchor : id
        anchor = from
        sel = shiftClick(ids, new Set([from]), from, from, to).sel
      }
      focusCard(to)
    } else if (k === ' ') {
      sel = toggle(sel, id)
      anchor = focus = id
    } else if (k === 'Enter') {
      anchor = focus = id
      openDetail(id)
    } else if (mod && k.toLowerCase() === 'a') {
      sel = new Set(ids)
    } else if (k === 'Escape') {
      if (sel.size) sel = new Set()
      else if (detailId !== null) closeDetail()
      else return
    } else if (k.toLowerCase() === 'm' && !mod && !e.altKey) {
      if (!sel.size) sel = new Set([id])
      tick().then(() => openMoveMenu(card, card))
    } else return
    e.preventDefault()
  }
</script>

<svelte:window onpointermove={onPointerMove} onpointerup={onPointerUp} onpointercancel={endDrag} />
<svelte:document
  onpointerdown={(e) => menu && !(e.target as HTMLElement).closest('.menu') && closeMenu(false)}
/>

<!-- svelte-ignore a11y_no_static_element_interactions -->
<div class="lib" class:has-detail={detailId !== null} onpointerdown={onPointerDown} onkeydown={onKeyDown}>
  <nav class="cats" aria-label={t.categories} bind:this={catsEl}>
    <h2>{t.categories}</h2>
    <button class="cat" data-cat="all" data-sys="1" aria-current={cat === 'all' ? 'true' : undefined} onclick={() => setCat('all')}>
      <Icon name="drag_indicator" class="grip" /><span class="nm">{t.all}</span><em>{lib?.manga.length ?? 0}</em>
    </button>
    {#each cats as c (c.id)}
      <button
        class="cat"
        class:drop={drag?.type === 'cards' && drag.drop === c.id}
        class:moving={drag?.type === 'cat' && drag.on && drag.id === c.id}
        class:bump={bumpCat === c.id}
        data-cat={c.id}
        data-sys={c.system ? '1' : undefined}
        aria-current={cat === c.id ? 'true' : undefined}
        aria-describedby={c.system ? undefined : 'cats-help'}
        onclick={() => !suppressClick && setCat(c.id)}
        animate:flip={{ duration: flipMs }}
      >
        <Icon name="drag_indicator" class="grip" /><span class="nm">{displayName(c, t.defaultCategory)}</span>
        {#if c.hidden}<span title={t.hiddenCategory}><Icon name="visibility_off" class="hid" /><span class="vh">{t.hiddenCategory}</span></span>{/if}
        <em>{c.mangaCount}</em>
      </button>
    {/each}
    {#if drag?.type === 'cat' && drag.on && drag.insY !== null}<div class="cat-ins" style:top="{drag.insY}px"></div>{/if}
    <p id="cats-help">{t.catsHelp}</p>
  </nav>

  <div class="gp">
    {#if sel.size}
      <div class="gbar selbar">
        <button class="ibtn" onclick={() => (sel = new Set())} aria-label={t.clearSelection}><Icon name="close" /></button>
        <h2 aria-live="polite">{t.selected(sel.size)}</h2>
        <span class="sp"></span>
        <button class="tbtn tonal" aria-haspopup="menu" aria-disabled={ro} onclick={(e) => openMoveMenu(e.currentTarget)} title={t.moveTo}>
          <Icon name="drive_file_move" /><span class="bl">{t.moveTo}</span>
        </button>
        <button class="tbtn" aria-disabled={ro} onclick={bulkCategories} title={t.categoriesEllipsis}><Icon name="label" /><span class="bl">{t.categoriesEllipsis}</span></button>
        <button class="tbtn" aria-disabled={ro} onclick={() => bulkRead(true)} title={t.markRead}><Icon name="done_all" /><span class="bl">{t.markRead}</span></button>
        <button class="tbtn" aria-disabled={ro} onclick={() => bulkRead(false)} title={t.markUnread}><Icon name="remove_done" /><span class="bl">{t.markUnread}</span></button>
        <button class="tbtn" aria-disabled={ro} onclick={bulkRemove} title={t.removeFromLibrary} aria-label={t.removeFromLibrary}>
          <Icon name="bookmark_remove" /><span class="bl">{t.remove}</span>
        </button>
      </div>
    {:else}
      <div class="gbar">
        <h2>{catLabel}</h2>
        <span class="cnt">{t.titlesCount(ids.length)}</span>
        <span class="sp"></span>
        <span class="cnt order">{alpha ? t.phoneOrderAlpha : t.phoneOrder}</span>
      </div>
    {/if}
    <!-- svelte-ignore a11y_click_events_have_key_events, a11y_no_static_element_interactions -->
    <div class="gscroll" bind:this={scrollEl} onclick={onScrollClick}>
      <div class="grid" class:selecting={sel.size > 0} role="listbox" aria-multiselectable="true" aria-label={t.gridLabel(catLabel)} bind:this={gridEl}>
        {#each shown as m (m.id)}
          <!-- svelte-ignore a11y_click_events_have_key_events -->
          <div
              class="card"
              class:sel={sel.has(m.id)}
              class:cur={detailId === m.id}
              class:flash={flashId === m.id}
              class:dragging={drag?.type === 'cards' && drag.on && drag.ids.includes(m.id)}
              role="option"
              aria-selected={sel.has(m.id)}
              tabindex={tabStop === m.id ? 0 : -1}
              data-id={m.id}
              aria-label={t.cardLabel(m.title, m.unreadCount)}
              onclick={(e) => onCardClick(e, m.id)}
              onfocus={() => (focus = m.id)}
              animate:flip={{ duration: flipMs }}
            >
              <Cover url={m.coverUrl} title={m.title} seed={m.id} />
              {#if m.unreadCount}<span class="unread" aria-hidden="true">{m.unreadCount}</span>{/if}
              <button class="ck" tabindex="-1" aria-label={t.selectTitle(m.title)} onclick={(e) => onCheck(e, m.id)}><i><Icon name="check" /></i></button>
            </div>
        {/each}
      </div>
      {#if lib && !ids.length}
        <div class="empty">
          <Icon name="collections_bookmark" />
          {#if lib.manga.length}<b>{t.emptyCatTitle}</b><span>{t.emptyCatBody}</span>{:else}<b>{t.emptyLibTitle}</b><span>{t.emptyLibBody}</span>{/if}
        </div>
      {/if}
    </div>
    <div class="hint" aria-hidden="true">
      <span><kbd>{t.shift}</kbd>+{t.click} {t.hintRange}</span>
      <span><kbd>{t.space}</kbd> {t.hintSelect}</span>
      <span><kbd>M</kbd> {t.hintMove}</span>
      <span><kbd>Alt</kbd>+<kbd>↑</kbd>/<kbd>↓</kbd> {t.hintReorder}</span>
      <span><kbd>{t.ctrl}</kbd>+<kbd>Z</kbd> {t.hintUndo}</span>
    </div>
  </div>

  {#if detailId !== null}
    {#key detailId}
      <Detail mangaId={detailId} enter={detailEnter} onclose={closeDetail} />
    {/key}
  {/if}
</div>

{#if menu}
  {@const targets = userCats.filter((c) => c.id !== cat)}
  <!-- svelte-ignore a11y_interactive_supports_focus -->
  <div class="menu" role="menu" aria-label={t.moveMenuLabel} tabindex="-1" style:left="{menu.left}px" style:top="{menu.top}px" bind:this={menuEl} onkeydown={menuKey}>
    {#each targets as c (c.id)}
      <button role="menuitem" onclick={() => menuMove(c.id)}><Icon name="label" />{c.name}</button>
    {/each}
    <small>{targets.length ? (cat === 'all' ? t.moveMenuFromAll : t.moveMenuFrom(catLabel)) : t.noOtherCategories}</small>
  </div>
{/if}

{#if drag?.on && drag.type === 'cards'}
  <div class="ghost" style:transform="translate({pointer.x + 10}px, {pointer.y + 10}px)">
    {#each drag.ids.slice(0, 3).reverse() as gid (gid)}
      {@const gm = app.mangaById.get(gid)}
      {#if gm}<Cover url={gm.coverUrl} title={gm.title} seed={gm.id} showTitle={false} />{/if}
    {/each}
    {#if drag.ids.length > 1}<em>{drag.ids.length}</em>{/if}
    {#if drag.label}<span class="lab">{drag.label}</span>{/if}
  </div>
{:else if drag?.on && drag.type === 'cat'}
  <div class="ghost catg" style:transform="translate({pointer.x + 10}px, {pointer.y + 10}px)">
    <span class="lab">{categoryName(lib, drag.id, t.all, t.defaultCategory)}</span>
  </div>
{:else if drag?.on && drag.type === 'band' && drag.rect}
  <div
    class="band"
    style:left="{drag.rect.left}px"
    style:top="{drag.rect.top}px"
    style:width="{Math.max(0, drag.rect.right - drag.rect.left)}px"
    style:height="{Math.max(0, drag.rect.bottom - drag.rect.top)}px"
  ></div>
{/if}
