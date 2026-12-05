<script lang="ts">
  // The Miko mark: white torii on the red disc (docs/miko/brand/torii_path.txt).
  let { class: cls = '' }: { class?: string } = $props()
</script>

<svg class="mark {cls}" viewBox="0 0 432 432" aria-hidden="true" focusable="false">
  <circle class="bm" cx="216" cy="216" r="216" />
  <path
    class="bp"
    d="M112,126 Q216,158 320,126 L320,158 Q216,190 112,158 Z M142,162 H174 L170,306 H132 Z M258,162 H290 L300,306 H262 Z M122,226 H310 V254 H122 Z M206,172 H226 V230 H206 Z"
  />
</svg>
