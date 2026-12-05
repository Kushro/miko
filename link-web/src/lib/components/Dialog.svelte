<script lang="ts">
  // Modal dialog: focus moves in on open and back on close, Tab stays inside, Esc and the scrim cancel.
  import type { Snippet } from 'svelte'

  let { labelId, wide = false, onclose, children }: { labelId: string; wide?: boolean; onclose: () => void; children: Snippet } = $props()

  let box: HTMLDivElement
  const before = document.activeElement as HTMLElement | null

  $effect(() => {
    const first = box.querySelector<HTMLElement>('[data-autofocus]') ?? box.querySelector<HTMLElement>('input,button')
    first?.focus({ preventScroll: true })
    return () => {
      if (before?.isConnected) before.focus({ preventScroll: true })
    }
  })

  function keydown(e: KeyboardEvent) {
    if (e.key === 'Escape') {
      e.preventDefault()
      e.stopPropagation()
      onclose()
      return
    }
    if (e.key !== 'Tab') return
    const items = [...box.querySelectorAll<HTMLElement>('button,input,select,summary,[tabindex="0"]')].filter((x) => !(x as HTMLButtonElement).disabled)
    if (!items.length) return
    const i = items.indexOf(document.activeElement as HTMLElement)
    if (e.shiftKey && i <= 0) {
      items[items.length - 1].focus()
      e.preventDefault()
    } else if (!e.shiftKey && i === items.length - 1) {
      items[0].focus()
      e.preventDefault()
    }
  }
</script>

<!-- Esc also works when focus fell out of the dialog (e.g. the focused button was removed). -->
<svelte:window
  onkeydown={(e) => {
    if (e.key === 'Escape' && box && !box.contains(document.activeElement)) {
      e.preventDefault()
      onclose()
    }
  }}
/>

<!-- svelte-ignore a11y_click_events_have_key_events, a11y_no_static_element_interactions -->
<div class="scrim" onclick={(e) => e.target === e.currentTarget && onclose()}>
  <div bind:this={box} class="dlg" class:wide role="dialog" aria-modal="true" aria-labelledby={labelId} tabindex="-1" onkeydown={keydown}>
    {@render children()}
  </div>
</div>
