<script lang="ts">
  // Pairing: six digits from the phone's Link screen. Errors by code (api.md): 401 invalid_code
  // with attempts left, 429 too_many_attempts and 423 pairing_locked with a countdown, 423
  // pairing_closed when no code is on screen.
  import { api, isApiError, NetworkError } from '../api/client'
  import { deviceNameFromUA, t } from '../i18n'
  import { app } from '../state/app.svelte'
  import Icon from './Icon.svelte'
  import Mark from './Mark.svelte'
  import type { IconName } from '../ui/icons'

  let code = $state('')
  let busy = $state(false)
  let error = $state<{ icon: IconName; text: string } | null>(null)
  let lockedUntil = $state(0)
  let now = $state(Date.now())
  let input: HTMLInputElement

  const secondsLeft = $derived(Math.max(0, Math.ceil((lockedUntil - now) / 1000)))
  const locked = $derived(secondsLeft > 0)
  const shown = $derived(locked ? { icon: 'timer' as IconName, text: t.pairLocked(secondsLeft) } : error)

  $effect(() => {
    input.focus({ preventScroll: true })
  })

  $effect(() => {
    if (!locked) return
    const timer = setInterval(() => {
      now = Date.now()
      if (now >= lockedUntil) {
        error = null
        input?.focus()
      }
    }, 250)
    return () => clearInterval(timer)
  })

  function oninput(e: Event & { currentTarget: HTMLInputElement }) {
    const v = e.currentTarget.value.replace(/\D/g, '').slice(0, 6)
    code = v.length > 3 ? `${v.slice(0, 3)} ${v.slice(3)}` : v
    e.currentTarget.value = code
  }

  async function submit(e: SubmitEvent) {
    e.preventDefault()
    const digits = code.replace(/\D/g, '')
    if (busy || locked || digits.length !== 6) return
    busy = true
    try {
      const session = await api.pair({ code: digits, deviceName: deviceNameFromUA(navigator.userAgent) })
      await app.paired(session)
    } catch (err) {
      code = ''
      if (err instanceof NetworkError) error = { icon: 'cloud_off', text: t.pairUnreachable }
      else if (isApiError(err, 'invalid_code')) error = { icon: 'error', text: t.pairWrong(err.body?.attemptsLeft ?? null) }
      else if (isApiError(err, 'too_many_attempts') || isApiError(err, 'pairing_locked')) {
        now = Date.now()
        lockedUntil = now + (err.body?.retryAfterSeconds ?? 60) * 1000
        error = null
      } else if (isApiError(err, 'pairing_closed')) error = { icon: 'info', text: t.pairClosed }
      else if (isApiError(err, 'bad_origin')) error = { icon: 'error', text: t.pairBadOrigin }
      else error = { icon: 'error', text: t.error.internal }
    } finally {
      busy = false
      if (!locked) queueMicrotask(() => input?.focus())
    }
  }
</script>

<div class="pair" role="main">
  <form onsubmit={submit} novalidate>
    <Mark />
    <h1>{t.pairTitle}</h1>
    <p>{app.pairRevoked ? t.pairBodyRevoked : t.pairBody}</p>
    <input
      bind:this={input}
      value={code}
      {oninput}
      inputmode="numeric"
      autocomplete="one-time-code"
      maxlength="7"
      placeholder="000 000"
      aria-label={t.pairCodeLabel}
      aria-describedby="perr"
      aria-invalid={shown ? 'true' : undefined}
      disabled={locked}
    />
    <div class="err" id="perr" role="alert">
      {#if shown}<Icon name={shown.icon} />{shown.text}{/if}
    </div>
    <button class="tbtn fill" type="submit" disabled={busy || locked || code.replace(/\D/g, '').length !== 6}>
      {#if busy}<Icon name="sync" class="spin" />{/if}{t.pairSubmit}
    </button>
  </form>
</div>
