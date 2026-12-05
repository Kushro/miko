<script lang="ts">
  // A cover from /img/cover/{id}. Until (or unless) it loads, a gradient seeded by the id stands in,
  // with the first letter and the title, like the prototype's covers.
  let { url, title, seed, showTitle = true }: { url: string; title: string; seed: number; showTitle?: boolean } = $props()

  let loaded = $state(false)
  let failed = $state(false)
  const hue = $derived((Math.abs(seed) * 47) % 360)
</script>

<span class="cv" class:loaded style:--h={hue} data-g={title.charAt(0)}>
  {#if !failed}
    <img src={url} alt="" loading="lazy" decoding="async" draggable="false" onload={() => (loaded = true)} onerror={() => (failed = true)} />
  {/if}
  {#if showTitle}<b>{title}</b>{/if}
</span>
