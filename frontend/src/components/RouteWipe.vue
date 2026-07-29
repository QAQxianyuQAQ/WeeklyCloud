<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

// Two transition modes:
//  slash — impactful diagonal 3-panel cut (all routes except report-detail)
//  cloud — 5-layer artistic cloud sea (report-detail only)
type WipeMode = 'slash' | 'cloud'

const route  = useRoute()
const active = ref(false)
const mode   = ref<WipeMode>('slash')
let timer: number | undefined

watch(() => route.fullPath, () => {
  window.clearTimeout(timer)
  active.value = false
  requestAnimationFrame(() => {
    mode.value   = route.name === 'report-detail' ? 'cloud' : 'slash'
    active.value = true
    // give all layers enough time to finish before removing active
    timer = window.setTimeout(
      () => { active.value = false },
      mode.value === 'cloud' ? 960 : 640,
    )
  })
})
</script>

<template>
  <div class="route-wipe" :class="[{ active }, mode]" aria-hidden="true">

    <!-- ── SLASH: 3 diagonal impact panels ──────────────────────── -->
    <template v-if="mode === 'slash'">
      <span class="sp sp1" />
      <span class="sp sp2" />
      <span class="sp sp3" />
    </template>

    <!-- ── CLOUD: 5 art-style image layers ──────────────────────── -->
    <template v-else>
      <!-- layer 5 — dark realistic photo (enters first) -->
      <svg class="cw cw5" viewBox="0 0 1440 320" preserveAspectRatio="none">
        <defs>
          <pattern id="p5" patternUnits="userSpaceOnUse" width="1440" height="320">
            <rect width="1440" height="320" fill="#1A0C06"/>
            <image href="/clouds/cloud-5.jpg" width="1440" height="320"
                   preserveAspectRatio="xMidYMid slice"/>
          </pattern>
        </defs>
        <path fill="url(#p5)"
          d="M0,320 L0,175 C72,142 144,198 216,165 C288,132 360,188 432,158
             C504,128 576,172 648,145 C720,118 792,162 864,138
             C936,114 1008,158 1080,132 C1152,106 1248,152 1344,128
             C1392,116 1416,136 1440,128 L1440,320 Z"/>
      </svg>
      <!-- layer 4 — pop-art sticker style -->
      <svg class="cw cw4" viewBox="0 0 1440 320" preserveAspectRatio="none">
        <defs>
          <pattern id="p4" patternUnits="userSpaceOnUse" width="1440" height="320">
            <rect width="1440" height="320" fill="#2C1810"/>
            <image href="/clouds/cloud-4.jpg" width="1440" height="320"
                   preserveAspectRatio="xMidYMid slice"/>
          </pattern>
        </defs>
        <path fill="url(#p4)"
          d="M0,320 L0,195 C88,163 176,215 264,185 C352,155 424,198 512,172
             C600,146 672,188 760,162 C848,136 920,178 1008,155
             C1096,132 1184,172 1272,150 C1344,132 1400,162 1440,150 L1440,320 Z"/>
      </svg>
      <!-- layer 3 — manga / comic book -->
      <svg class="cw cw3" viewBox="0 0 1440 320" preserveAspectRatio="none">
        <defs>
          <pattern id="p3" patternUnits="userSpaceOnUse" width="1440" height="320">
            <rect width="1440" height="320" fill="#4A2E20"/>
            <image href="/clouds/cloud-3.jpg" width="1440" height="320"
                   preserveAspectRatio="xMidYMid slice"/>
          </pattern>
        </defs>
        <path fill="url(#p3)"
          d="M0,320 L0,208 C96,178 192,225 288,198 C376,174 456,212 544,188
             C632,164 720,205 808,180 C896,155 976,192 1064,170
             C1152,148 1256,184 1352,162 C1408,150 1440,168 1440,162 L1440,320 Z"/>
      </svg>
      <!-- layer 2 — black & white ink sketch -->
      <svg class="cw cw2" viewBox="0 0 1440 320" preserveAspectRatio="none">
        <defs>
          <pattern id="p2" patternUnits="userSpaceOnUse" width="1440" height="320">
            <rect width="1440" height="320" fill="#6D4C41"/>
            <image href="/clouds/cloud-2.jpg" width="1440" height="320"
                   preserveAspectRatio="xMidYMid slice"/>
          </pattern>
        </defs>
        <path fill="url(#p2)"
          d="M0,320 L0,222 C104,196 208,235 312,212 C400,192 480,225 568,205
             C656,185 744,218 832,198 C920,178 1008,210 1096,192
             C1184,174 1288,206 1384,188 C1420,180 1440,192 1440,188 L1440,320 Z"/>
      </svg>
      <!-- layer 1 — watercolor (enters last, lightest) -->
      <svg class="cw cw1" viewBox="0 0 1440 320" preserveAspectRatio="none">
        <defs>
          <pattern id="p1" patternUnits="userSpaceOnUse" width="1440" height="320">
            <rect width="1440" height="320" fill="#EAD8C5"/>
            <image href="/clouds/cloud-1.jpg" width="1440" height="320"
                   preserveAspectRatio="xMidYMid slice"/>
          </pattern>
        </defs>
        <path fill="url(#p1)"
          d="M0,320 L0,238 C120,215 240,248 360,228 C450,212 530,238 620,218
             C710,198 800,228 890,208 C980,188 1070,218 1160,200
             C1250,182 1340,210 1400,198 C1432,192 1440,200 1440,198 L1440,320 Z"/>
      </svg>
    </template>

  </div>
</template>

<style scoped>
.route-wipe {
  position: fixed;
  inset: 0;
  z-index: 1100;
  overflow: hidden;
  pointer-events: none;
}

/* ── SLASH panels ──────────────────────────────────────────────── */
.sp {
  position: absolute;
  inset: -32% -18%;        /* overshoot all edges so skew never shows gaps */
  transform: translateX(-145%) skewX(-18deg);
}
.sp1 { background: var(--espresso); }
.sp2 { background: var(--dark-roast); }
.sp3 {
  /* narrow amber accent; sits in front of sp1/sp2 */
  inset: -32% -14%;
  background: var(--amber);
  opacity: .72;
}

.route-wipe.active.slash .sp1 { animation: slash-cut 560ms   0ms var(--ease-pop) both; }
.route-wipe.active.slash .sp2 { animation: slash-cut 560ms  28ms var(--ease-pop) both; }
.route-wipe.active.slash .sp3 { animation: slash-cut 520ms  52ms var(--ease-pop) both; }

@keyframes slash-cut {
  0%   { transform: translateX(-145%) skewX(-18deg); }
  /* arrive with a micro-bounce that reads as "impact" */
  36%  { transform: translateX(0%)    skewX(-18deg); }
  44%  { transform: translateX(3.5%)  skewX(-21deg); }
  52%  { transform: translateX(-1%)   skewX(-17deg); }
  60%  { transform: translateX(0%)    skewX(-18deg); }
  100% { transform: translateX(155%)  skewX(-18deg); }
}

/* ── CLOUD SVG layers ──────────────────────────────────────────── */
.cw {
  position: absolute;
  bottom: -6px;
  left: 0;
  width: 100%;
  height: 68vh;
  transform: translateY(108%);
}

.route-wipe.active.cloud .cw5 { animation: cloud-wave 700ms   0ms var(--ease-spring) both; }
.route-wipe.active.cloud .cw4 { animation: cloud-wave 700ms  48ms var(--ease-spring) both; }
.route-wipe.active.cloud .cw3 { animation: cloud-wave 700ms  96ms var(--ease-spring) both; }
.route-wipe.active.cloud .cw2 { animation: cloud-wave 700ms 144ms var(--ease-spring) both; }
.route-wipe.active.cloud .cw1 { animation: cloud-wave 700ms 192ms var(--ease-spring) both; }

@keyframes cloud-wave {
  0%       { transform: translateY(108%); }
  44%, 56% { transform: translateY(-8%); }
  100%     { transform: translateY(-118%); }
}

/* ── Reduced-motion overrides ──────────────────────────────────── */
@media (prefers-reduced-motion: reduce) {
  .route-wipe.active.slash .sp1,
  .route-wipe.active.slash .sp2,
  .route-wipe.active.slash .sp3 {
    animation: fade-flash 480ms var(--ease-pop) both;
  }
  .route-wipe.active.cloud .cw1,
  .route-wipe.active.cloud .cw2,
  .route-wipe.active.cloud .cw3,
  .route-wipe.active.cloud .cw4,
  .route-wipe.active.cloud .cw5 {
    animation: fade-flash 500ms var(--ease-spring) both;
  }
  @keyframes fade-flash {
    0%, 100% { opacity: 0; }
    50%      { opacity: .22; }
  }
}
</style>
