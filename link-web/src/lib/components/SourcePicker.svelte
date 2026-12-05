<script lang="ts">
  // Picks where to search: ONE source (each row is a button), or a custom set (checkboxes) that can
  // be saved on the phone as a group ("preset"). The phone's groups can be renamed, edited or
  // deleted here. Filters: name, language and kind. All native controls, so it works by keyboard.
  import type { SourceGroupKind, SourcesResponse } from '../api/types'
  import { t } from '../i18n'
  import { allSources, filterSources, groupOf, presets, scopeSources, type Scope } from '../search'
  import { explore } from '../state/explore.svelte'
  import Dialog from './Dialog.svelte'
  import Icon from './Icon.svelte'
  import KindChip from './KindChip.svelte'

  let {
    mode,
    sources,
    scope,
    onclose,
    onapply,
  }: { mode: 'one' | 'many'; sources: SourcesResponse; scope: Scope; onclose: () => void; onapply: (s: Scope) => void } = $props()

  const all = $derived(allSources(sources))
  const langs = $derived([...new Set(all.map((s) => s.lang))].sort())
  let text = $state('')
  let lang = $state<string>('')
  let group = $state<SourceGroupKind | ''>('')
  /** Ticked sources (custom mode), starting from what the current scope searches. */
  let picked = $state<string[]>(initialPicked())
  /** Editing the members of this phone group (Save writes it back). */
  let editing = $state<string | null>(null)
  /** The name form: a new group from the ticked sources, or a rename. */
  let naming = $state<{ kind: 'new' } | { kind: 'rename'; from: string } | null>(null)
  let name = $state('')
  let saving = $state(false)
  /** The group waiting for "Delete?" to be confirmed, inline. */
  let confirming = $state<string | null>(null)

  const shown = $derived(filterSources(all, { text, lang: lang || null, group: group || null }))
  const pickedSet = $derived(new Set(picked))

  function initialPicked(): string[] {
    if (scope.kind === 'default') return []
    return scopeSources(sources, scope)?.map((s) => s.id) ?? []
  }

  function toggle(id: string, on: boolean) {
    picked = on ? [...picked.filter((x) => x !== id), id] : picked.filter((x) => x !== id)
  }

  function editPreset(presetName: string) {
    const p = presets(sources).find((x) => x.name === presetName)
    if (!p) return
    editing = p.name
    picked = [...p.sourceIds]
    naming = null
  }

  function startNaming(n: { kind: 'new' } | { kind: 'rename'; from: string }) {
    naming = n
    name = n.kind === 'rename' ? n.from : ''
  }

  async function saveName(e: SubmitEvent) {
    e.preventDefault()
    if (!naming || saving) return
    saving = true
    try {
      if (naming.kind === 'new') {
        const p = await explore.savePreset({ name, sourceIds: picked })
        if (p) onapply({ kind: 'preset', name: p.name })
      } else {
        const from = naming.from
        const members = presets(sources).find((x) => x.name === from)?.sourceIds ?? []
        if (await explore.savePreset({ name, sourceIds: members }, from)) naming = null
      }
    } finally {
      saving = false
    }
  }

  async function saveEdited() {
    if (!editing || saving) return
    saving = true
    try {
      const p = await explore.savePreset({ name: editing, sourceIds: picked }, editing)
      if (p) onapply({ kind: 'preset', name: p.name })
    } finally {
      saving = false
    }
  }

  async function remove(presetName: string) {
    confirming = null
    if (await explore.deletePreset(presetName)) {
      if (editing === presetName) editing = null
    }
    // The button that had focus is gone with its row: keep focus inside the dialog.
    document.querySelector<HTMLElement>('.sp-text')?.focus()
  }

  function apply() {
    if (!picked.length) return
    onapply(picked.length === 1 ? { kind: 'source', id: picked[0] } : { kind: 'custom', ids: picked })
  }
</script>

<Dialog labelId="sp-t" wide {onclose}>
  <h3 id="sp-t">{editing ? t.editGroupTitle(editing) : mode === 'one' ? t.pickerOneTitle : t.pickerManyTitle}</h3>
  <div class="sp-filters">
    <input class="sp-text" type="search" bind:value={text} placeholder={t.pickerFilter} aria-label={t.pickerFilter} data-autofocus />
    <label>
      <span class="vh">{t.pickerLanguage}</span>
      <select bind:value={lang} aria-label={t.pickerLanguage}>
        <option value="">{t.anyLanguage}</option>
        {#each langs as l (l)}<option value={l}>{l.toUpperCase()}</option>{/each}
      </select>
    </label>
    <label>
      <span class="vh">{t.pickerKind}</span>
      <select bind:value={group} aria-label={t.pickerKind}>
        <option value="">{t.anyKind}</option>
        <option value="built-in">{t.groupBuiltIn}</option>
        <option value="extensions">{t.groupExtensions}</option>
      </select>
    </label>
  </div>

  <div class="sp-list" role="group" aria-labelledby="sp-t">
    {#each shown as s (s.id)}
      {#if mode === 'one' && !editing}
        <button class="opt" type="button" aria-current={scope.kind === 'source' && scope.id === s.id ? 'true' : undefined} onclick={() => onapply({ kind: 'source', id: s.id })}>
          <KindChip kind={s.kind} /><span>{s.name}</span>{#if s.pinned}<Icon name="push_pin" />{/if}<small>{s.lang.toUpperCase()}</small>
        </button>
      {:else}
        <label class="opt">
          <input type="checkbox" checked={pickedSet.has(s.id)} onchange={(e) => toggle(s.id, e.currentTarget.checked)} />
          <KindChip kind={s.kind} /><span>{s.name}</span>{#if s.pinned}<Icon name="push_pin" />{/if}<small>{s.lang.toUpperCase()} · {groupOf(s) === 'built-in' ? t.groupBuiltIn : t.groupExtensions}</small>
        </label>
      {/if}
    {:else}
      <p>{t.noSourcesMatch}</p>
    {/each}
  </div>

  {#if mode === 'many' && !editing && presets(sources).length}
    <div class="sp-groups">
      <h4>{t.groupsTitle}</h4>
      {#each presets(sources) as p (p.name)}
        <div class="sp-group">
          <span><b>{p.name}</b> <small>{t.scopeCustom(p.sourceIds.length)}{p.active ? ` · ${t.activeOnPhone}` : ''}</small></span>
          <button class="tbtn" type="button" onclick={() => startNaming({ kind: 'rename', from: p.name })}>{t.renameGroup}</button>
          <button class="tbtn" type="button" onclick={() => editPreset(p.name)}>{t.editGroup}</button>
          <button class="tbtn" type="button" aria-expanded={confirming === p.name} onclick={() => (confirming = confirming === p.name ? null : p.name)}>{t.deleteGroup}</button>
        </div>
        {#if confirming === p.name}
          <div class="sp-confirm" role="alert">
            <span><b>{t.deleteGroupTitle(p.name)}</b> {t.deleteGroupBody}</span>
            <button class="tbtn" type="button" onclick={() => (confirming = null)}>{t.cancel}</button>
            <button class="tbtn fill" type="button" onclick={() => remove(p.name)}>{t.deleteGroup}</button>
          </div>
        {/if}
      {/each}
    </div>
  {/if}

  {#if naming}
    <form class="sp-name" onsubmit={saveName}>
      <label for="sp-name">{naming.kind === 'rename' ? t.renameGroupTitle(naming.from) : t.groupName}</label>
      <!-- svelte-ignore a11y_autofocus -->
      <input id="sp-name" bind:value={name} maxlength="64" autocomplete="off" autofocus />
      <button class="tbtn" type="button" onclick={() => (naming = null)}>{t.cancel}</button>
      <button class="tbtn fill" type="submit" disabled={saving || !name.trim()}>{t.groupSave}</button>
    </form>
  {/if}

  <div class="dlg-act">
    {#if mode === 'many' || editing}
      <span class="sp-count" role="status">{t.selected(picked.length)}</span>
      {#if picked.length}<button class="tbtn" type="button" onclick={() => (picked = [])}>{t.pickerClear}</button>{/if}
      {#if !editing}
        <button class="tbtn" type="button" disabled={!picked.length} onclick={() => startNaming({ kind: 'new' })}>{t.saveAsGroup}</button>
      {/if}
    {/if}
    <button class="tbtn" type="button" onclick={onclose}>{t.cancel}</button>
    {#if editing}
      <button class="tbtn fill" type="button" disabled={saving || !picked.length} onclick={saveEdited}>{t.groupSave}</button>
    {:else if mode === 'many'}
      <button class="tbtn fill" type="button" disabled={!picked.length} onclick={apply}>{t.pickerApply(picked.length)}</button>
    {/if}
  </div>
</Dialog>
