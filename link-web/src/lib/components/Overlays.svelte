<script lang="ts">
  import { t } from '../i18n'
  import { ui } from '../state/ui.svelte'
  import DialogHost from './DialogHost.svelte'
  import Icon from './Icon.svelte'

  function runAction() {
    const action = ui.snack?.action
    ui.dismissSnack()
    action?.run()
  }
</script>

<div class="layer">
  <div class="toasts" aria-live="polite">
    {#each ui.toasts as toast (toast.id)}
      <div class="toast" class:out={toast.leaving}><Icon name="smartphone" /><span><small>{toast.sub}</small>{toast.message}</span></div>
    {/each}
  </div>
  <DialogHost />
  <div aria-live="polite">
    {#if ui.snack}
      {#key ui.snack?.id}
        <div class="snack" role="status">
          <span>{ui.snack?.message}</span>
          {#if ui.snack?.action}<button onclick={runAction}>{ui.snack?.action?.label}</button>{/if}
          <button class="vh" onclick={() => ui.dismissSnack()}>{t.close}</button>
        </div>
      {/key}
    {/if}
  </div>
</div>
