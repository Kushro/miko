<script lang="ts">
  import { t } from '../i18n'
  import { app, type Route } from '../state/app.svelte'
  import { theme } from '../state/theme.svelte'
  import Icon from './Icon.svelte'
  import Mark from './Mark.svelte'
  import type { IconName } from '../ui/icons'

  const items: { name: Route['name']; icon: IconName; iconOn: IconName; label: string }[] = [
    { name: 'library', icon: 'collections_bookmark', iconOn: 'collections_bookmark_fill', label: t.navLibrary },
    { name: 'explore', icon: 'explore', iconOn: 'explore_fill', label: t.navExplore },
    { name: 'downloads', icon: 'download', iconOn: 'download_fill', label: t.navDownloads },
  ]

  const current = $derived(app.route.name === 'reader' ? 'library' : app.route.name)
  const phone = $derived(app.session?.phone)
  const connLabel = $derived(app.conn === 'ok' ? t.connOk : app.conn === 'retry' ? t.connRetry : t.connDown)
  const themeIcon: IconName = $derived(theme.mode === 'light' ? 'light_mode' : theme.mode === 'dark' ? 'dark_mode' : 'contrast')

  function count(name: Route['name']): number | null {
    if (name === 'library') return app.library?.manga.length ?? null
    if (name === 'downloads') return app.queueCount || null
    return null
  }

  function go(e: MouseEvent, name: Route['name']) {
    if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return
    e.preventDefault()
    if (app.route.name !== name) app.navigate({ name } as Route)
  }
</script>

<nav class="rail" aria-label={t.railLabel}>
  <div class="rail-brand"><Mark /><span>{t.appName}<small>{t.brandSub}</small></span></div>
  {#each items as it (it.name)}
    {@const n = count(it.name)}
    <a
      class="rail-i"
      href={it.name === 'library' ? '/' : `/${it.name}`}
      aria-current={current === it.name ? 'page' : undefined}
      onclick={(e) => go(e, it.name)}
      aria-label={it.label}
    >
      <Icon name={current === it.name ? it.iconOn : it.icon} /><span class="lb">{it.label}</span>{#if n != null}<em aria-hidden="true">{n}</em>{/if}
    </a>
  {/each}
  <div class="rail-sp"></div>
  <button class="theme-btn" onclick={() => theme.cycle()} aria-label={t.theme[theme.mode]} title={t.theme[theme.mode]}>
    <Icon name={themeIcon} /><span class="lb">{t.theme[theme.mode]}</span>
  </button>
  <span class="dev-dot" role="status" aria-label={connLabel} title={connLabel}><i class="dot"></i></span>
  <div class="dev" role="status">
    <b><Icon name="smartphone" />{phone?.model ?? '—'}</b>
    <span class="st"><i class="dot"></i>{connLabel}</span>
    {#if phone}
      {@const st = t.phoneStatus(phone.wifiName ?? null, phone.batteryPercent ?? null, !!phone.charging)}
      {#if st}<span>{st}</span>{/if}
    {/if}
    <span>{t.scopeLine(app.readOnly)}</span>
    {#if app.settings?.incognito || phone?.incognito}<span>{t.incognito}</span>{/if}
    <button class="link" onclick={() => app.unpair()}>{t.unpair}</button>
  </div>
</nav>
