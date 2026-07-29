<template>
  <div class="sticker-field" aria-hidden="true">
    <img class="sticker camera"  src="/stickers/camera.png"  alt="" />
    <img class="sticker flower"  src="/stickers/flower.png"  alt="" />
    <img class="sticker car"     src="/stickers/car.png"     alt="" />
    <img class="sticker cat"     src="/stickers/cat.png"     alt="" />
    <img class="sticker bike"    src="/stickers/bicycle.png" alt="" />
  </div>
</template>

<style scoped>
.sticker-field {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.sticker {
  position: absolute;
  opacity: .72;
  object-fit: contain;
  filter: drop-shadow(4px 6px 5px rgb(16 10 4 / 40%));
  will-change: transform;
}

/* ── positions ─────────────────────────────────── */
.camera {
  top: 2%;
  left: max(1%, calc(50% - 680px));
  width: 82px;
  transform: rotate(-11deg);
  animation: float-a 6.4s ease-in-out infinite;
}
.flower {
  top: 20%;
  right: max(1%, calc(50% - 700px));
  width: 66px;
  transform: rotate(9deg);
  animation: float-b 7.1s ease-in-out infinite;
}
.car {
  top: 52%;
  left: max(.5%, calc(50% - 720px));
  width: 116px;
  transform: rotate(-5deg);
  animation: float-c 8.0s ease-in-out infinite;
}
.cat {
  top: 38%;
  right: max(1.5%, calc(50% - 695px));
  width: 78px;
  transform: rotate(6deg);
  animation: float-a 5.8s 1.3s ease-in-out infinite;
}
.bike {
  bottom: 9%;
  right: max(1%, calc(50% - 700px));
  width: 112px;
  transform: rotate(8deg);
  animation: float-b 7.6s 2.1s ease-in-out infinite;
}

/* ── float keyframes (3 independent rhythms) ──── */
@keyframes float-a {
  0%, 100% { transform: translateY(0)    rotate(-11deg); }
  50%      { transform: translateY(-12px) rotate(-9deg); }
}
@keyframes float-b {
  0%, 100% { transform: translateY(0)    rotate(9deg); }
  50%      { transform: translateY(-9px) rotate(7deg); }
}
@keyframes float-c {
  0%, 100% { transform: translateY(0)     rotate(-5deg); }
  50%      { transform: translateY(-14px) rotate(-3.5deg); }
}

/* cat has its own inline rotation, override cleanly */
.cat { animation-name: float-cat; }
@keyframes float-cat {
  0%, 100% { transform: translateY(0)    rotate(6deg); }
  50%      { transform: translateY(-10px) rotate(4deg); }
}
.bike { animation-name: float-bike; }
@keyframes float-bike {
  0%, 100% { transform: translateY(0)    rotate(8deg); }
  50%      { transform: translateY(-11px) rotate(6.5deg); }
}

@media (max-width: 900px) { .sticker { opacity: .38; } }
@media (max-width: 620px) { .sticker-field { display: none; } }
@media (prefers-reduced-motion: reduce) { .sticker { animation: none !important; } }
</style>
