<template>
  <RouterLink class="brand" to="/" aria-label="云上周报首页">
    <span class="brand-monogram" aria-hidden="true">W</span>
    <span class="brand-copy">
      <strong>Weekly Cloud</strong>
      <small>云上周报</small>
    </span>
  </RouterLink>
</template>

<style scoped>
.brand {
  display: inline-flex;
  min-width: 0;
  align-items: center;
  gap: 9px;
}
.brand-monogram {
  position: relative;
  color: var(--yellow);
  font-family: var(--font-display);
  font-size: 38px;
  font-style: italic;
  font-weight: 900;
  line-height: .9;
  /* 色差效果：琥珀 + 青 */
  text-shadow: 2.5px 0 var(--amber), -1.5px 0 var(--electric-cyan);
}
.brand-copy { display: grid; min-width: 0; line-height: 1.05; }
.brand-copy strong {
  overflow: hidden;
  font-family: var(--font-display);
  font-size: 18px;
  font-style: italic;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.brand-copy small {
  margin-top: 3px;
  color: var(--mist);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: .22em;
}
@media (max-width: 480px) {
  .brand-monogram { font-size: 32px; }
  .brand-copy strong { font-size: 15px; }
}
</style>
