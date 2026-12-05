<script lang="ts">
  import type { SourceKindDto } from '../api/types'
  import { t } from '../i18n'

  let { kind }: { kind: SourceKindDto | null | undefined } = $props()
  const builtIn = $derived(kind === 'built-in' || kind === 'built-in-dedicated')
</script>

{#if kind}<span class="kind {builtIn ? 'int' : 'ext'}">{builtIn ? t.kindBuiltIn : t.kindExtension}</span>{/if}
