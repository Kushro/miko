<script lang="ts">
  import { t } from '../i18n'
  import { displayName } from '../library'
  import { ui } from '../state/ui.svelte'
  import Cover from './Cover.svelte'
  import Dialog from './Dialog.svelte'
  import Icon from './Icon.svelte'

  const d = $derived(ui.dialog)
  let checked = $state<number[]>([])

  $effect(() => {
    if (d?.kind === 'categories') checked = [...d.checked]
  })

  function toggle(id: number, on: boolean) {
    checked = on ? [...new Set([...checked, id])] : checked.filter((x) => x !== id)
  }
</script>

{#if d?.kind === 'categories'}
  <Dialog labelId="dlg-t" onclose={() => ui.closeDialog()}>
    <h3 id="dlg-t">{d.title}</h3>
    <p>{d.body}</p>
    <div role="group" aria-labelledby="dlg-t">
      {#each d.categories as c, i (c.id)}
        <label class="opt">
          <input
            type="checkbox"
            checked={checked.includes(c.id)}
            onchange={(e) => toggle(c.id, e.currentTarget.checked)}
            data-autofocus={i === 0 ? '' : undefined}
          />
          <span>{displayName(c, t.defaultCategory)}</span>
          {#if d.defaultIds.includes(c.id)}<small>{t.phoneDefault}</small>{/if}
        </label>
      {/each}
    </div>
    <div class="dlg-act">
      <button class="tbtn" onclick={() => ui.closeDialog()}>{t.cancel}</button>
      <button class="tbtn fill" onclick={() => ui.resolveDialog(d.categories.map((c) => c.id).filter((id) => checked.includes(id)))}>{d.confirm}</button>
    </div>
  </Dialog>
{:else if d?.kind === 'duplicates'}
  <Dialog labelId="dlg-t" wide onclose={() => ui.closeDialog()}>
    <h3 id="dlg-t">{t.dupTitle}</h3>
    <div class="sub">{d.title} · {d.sourceName}</div>
    <p>{t.dupBody(d.duplicates.length)}</p>
    <div class="dups">
      {#each d.duplicates as dup (dup.manga.id)}
        <div class="dup">
          <span class="cvw">
            <Cover url={dup.manga.coverUrl} title={dup.manga.title} seed={dup.manga.id} />
            {#if dup.kind === 'possible'}<span class="pd">{t.possibleDuplicate}</span>{/if}
          </span>
          <b>{dup.manga.title}</b>
          <small>{dup.manga.sourceName}{dup.manga.chapterCount > 0 ? ` · ${t.chaptersCount(dup.manga.chapterCount)}` : ''}</small>
          <button class="tbtn out" onclick={() => ui.resolveDialog({ action: 'open', mangaId: dup.manga.id })}>{t.open}</button>
          <button class="tbtn" onclick={() => ui.resolveDialog({ action: 'migrate', fromMangaId: dup.manga.id })}>{t.migrate}</button>
        </div>
      {/each}
    </div>
    <div class="dlg-act">
      <button class="tbtn" data-autofocus onclick={() => ui.closeDialog()}>{t.cancel}</button>
      <button class="tbtn tonal" onclick={() => ui.resolveDialog({ action: 'anyway' })}><Icon name="add" />{t.addAnyway}</button>
    </div>
  </Dialog>
{:else if d?.kind === 'confirm'}
  <Dialog labelId="dlg-t" onclose={() => ui.closeDialog()}>
    <h3 id="dlg-t">{d.title}</h3>
    <p>{d.body}</p>
    <div class="dlg-act">
      <button class="tbtn" data-autofocus onclick={() => ui.closeDialog()}>{t.cancel}</button>
      <button class="tbtn fill" onclick={() => ui.resolveDialog(true)}>{d.confirm}</button>
    </div>
  </Dialog>
{/if}
