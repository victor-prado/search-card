<template>
  <div class="fullscreen flex flex-center text-center q-pa-md not-found">
    <div>
      <div class="font-display not-found__code">404</div>
      <p class="text-muted">Esta página não existe.</p>
      <router-link to="/">Voltar para a busca</router-link>
    </div>
  </div>
</template>

<style scoped lang="scss">
.not-found {
  background: var(--bg);
}

.not-found__code {
  font-size: 96px;
  font-weight: 700;
  line-height: 1;
  color: var(--accent);
}
</style>
