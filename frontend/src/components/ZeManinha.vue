<template>
  <img
    :src="SOURCES[expressao]"
    :alt="alt ?? ''"
    :aria-hidden="alt ? undefined : 'true'"
    :width="Math.round((size * 128) / 144)"
    :height="size"
    class="ze-maninha"
    draggable="false"
  />
</template>

<script setup lang="ts">
import comemorando from '@/assets/marca/ze-maninha-comemorando.svg';
import feliz from '@/assets/marca/ze-maninha-feliz.svg';
import ops from '@/assets/marca/ze-maninha-ops.svg';
import pensando from '@/assets/marca/ze-maninha-pensando.svg';
import piscadinha from '@/assets/marca/ze-maninha-piscadinha.svg';

/**
 * The mascot, Zé Maninha, with his sisters (the Manas) as a crown (docs/marca/README.md):
 * feliz = default/welcome, piscadinha = tips, pensando = loading, comemorando = found it, ops = nothing found/error.
 */
export type Expressao = 'feliz' | 'piscadinha' | 'pensando' | 'comemorando' | 'ops';

const SOURCES: Record<Expressao, string> = { feliz, piscadinha, pensando, comemorando, ops };

withDefaults(
  defineProps<{
    expressao?: Expressao;
    /** Height in px. The crown needs ~38px (eyes ~60px): smaller than that, use the logo's plain drop. */
    size?: number;
    /** Leave empty when decorative (the default). */
    alt?: string;
  }>(),
  { expressao: 'feliz', size: 120 },
);
</script>

<style scoped lang="scss">
.ze-maninha {
  display: block;
  flex: none;
  user-select: none;
}
</style>
