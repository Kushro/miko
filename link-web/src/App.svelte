<script lang="ts">
  // Shell: pairing, or rail + main view + overlays. Connection state (WebSocket heartbeat) drives the
  // reconnecting banner and the phone-unreachable screen; read-only shows a sticky notice.
  import { onMount } from 'svelte'
  import Downloads from './lib/components/Downloads.svelte'
  import Explore from './lib/components/Explore.svelte'
  import Icon from './lib/components/Icon.svelte'
  import Library from './lib/components/Library.svelte'
  import Overlays from './lib/components/Overlays.svelte'
  import Pairing from './lib/components/Pairing.svelte'
  import Rail from './lib/components/Rail.svelte'
  import Reader from './lib/components/Reader.svelte'
  import { lang, t } from './lib/i18n'
  import { app, RETRY_ATTEMPTS } from './lib/state/app.svelte'
  import { theme } from './lib/state/theme.svelte'
  import { ui } from './lib/state/ui.svelte'

  onMount(() => {
    document.documentElement.lang = lang
    document.title = t.appName
    theme.apply()
    void app.boot()
  })

  function onKey(e: KeyboardEvent) {
    const target = e.target as HTMLElement
    const typing = target.matches('input:not([type=range]):not([type=checkbox]), textarea')
    if ((e.ctrlKey || e.metaKey) && !e.shiftKey && e.key.toLowerCase() === 'z' && !typing && !ui.dialog) {
      if (ui.triggerUndo()) e.preventDefault()
    }
  }
</script>

<svelte:window onkeydown={onKey} />

{#if app.phase === 'boot'}
  <div class="boot" role="status"><Icon name="sync" class="spin" /></div>
{:else if app.phase === 'pair'}
  <Pairing />
{:else}
  <div class="app" data-conn={app.conn}>
    <a class="skip" href="#main">{t.skipToContent}</a>
    <Rail />
    <main class="main" id="main" tabindex="-1">
      <div aria-live="polite">
        {#if app.conn === 'retry'}
          <div class="banner"><Icon name="sync" class="spin" />{t.bannerRetry(app.retryN, RETRY_ATTEMPTS)}</div>
        {:else if app.conn === 'ok' && app.readOnly}
          <div class="banner info"><Icon name="visibility" />{t.bannerReadOnly}</div>
        {/if}
      </div>
      <div class="view">
        {#if !app.library}
          {#if app.conn === 'ok'}<div class="boot" role="status"><Icon name="sync" class="spin" /></div>{/if}
        {:else if app.route.name === 'reader'}
          {#key app.route.chapterId}<Reader chapterId={app.route.chapterId} />{/key}
        {:else if app.route.name === 'explore'}
          <Explore />
        {:else if app.route.name === 'downloads'}
          <Downloads />
        {:else}
          <Library />
        {/if}
      </div>
      {#if app.conn === 'down'}
        <div class="state" role="alert">
          <div>
            <Icon name="cloud_off" class="big" />
            {#if app.stopReason}
              <h2>{t.stoppedTitle}</h2>
              <p>{t.stopReason[app.stopReason]}</p>
              <p>{t.stoppedHint}</p>
            {:else}
              <h2>{t.downTitle}</h2>
              <ul>{#each t.downTips as tip (tip)}<li>{tip}</li>{/each}</ul>
            {/if}
            <button class="tbtn fill" style="margin-top:8px" onclick={() => app.retryNow()}><Icon name="refresh" />{t.retry}</button>
          </div>
        </div>
      {/if}
    </main>
    <Overlays />
  </div>
{/if}
