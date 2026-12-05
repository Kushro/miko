<script lang="ts">
  import { ICONS, type IconName } from '../ui/icons'

  let { name, class: cls = '' }: { name: IconName; class?: string } = $props()
</script>

<svg class="ms {cls}" viewBox="0 -960 960 960" aria-hidden="true" focusable="false"><path d={ICONS[name]} /></svg>
