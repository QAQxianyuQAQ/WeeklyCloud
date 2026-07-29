<template>
  <div class="sticker-field" aria-hidden="true">
    <img class="sticker camera" src="/stickers/camera.png" alt="" />
    <img class="sticker flower" src="/stickers/flower.png" alt="" />
    <img class="sticker car" src="/stickers/car.png" alt="" />
    <img class="sticker bike" src="/stickers/bicycle.png" alt="" />
  </div>
</template>

<style scoped>
.sticker-field { position: absolute; inset: 0; z-index: 0; overflow: hidden; pointer-events: none; }
.sticker {
  position: absolute;
  width: 86px;
  opacity: .68;
  object-fit: contain;
  filter: drop-shadow(4px 5px 4px rgb(16 16 16 / 35%));
}
.camera { top: 2%; left: max(1%, calc(50% - 670px)); transform: rotate(-11deg); }
.flower { top: 23%; right: max(1%, calc(50% - 685px)); width: 64px; transform: rotate(9deg); }
.car { top: 59%; left: max(.5%, calc(50% - 700px)); width: 112px; transform: rotate(-5deg); }
.bike { right: max(1%, calc(50% - 685px)); bottom: 8%; width: 108px; transform: rotate(8deg); }
@media (max-width: 900px) { .sticker { opacity: .32; } }
@media (max-width: 620px) { .sticker-field { display: none; } }
</style>
