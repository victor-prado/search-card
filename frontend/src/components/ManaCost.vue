<template>
  <span v-if="faces.length" class="mana-cost" role="img" :aria-label="`Custo de mana ${cost}`">
    <template v-for="(face, i) in faces" :key="i">
      <span v-if="i > 0" class="mana-cost__sep" aria-hidden="true">//</span>
      <span
        v-for="(s, j) in face"
        :key="j"
        class="mana-pip tabular-nums"
        :class="{ 'mana-pip--small': s.label.length > 1 }"
        :style="pipStyle(s)"
        :title="`{${s.symbol}}`"
        aria-hidden="true"
        >{{ s.label }}</span
      >
    </template>
  </span>
  <span v-else class="text-muted">—</span>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import { parseManaCost, type ManaSymbol } from '@/utils/mana';

const props = defineProps<{ cost: string | null }>();

const faces = computed(() => parseManaCost(props.cost));

/** Generic mana is grey (the mockup's C color); hybrids are split between their two colors. */
function pipStyle(s: ManaSymbol) {
  const [a, b] = s.colors.map((c) => `var(--mana-${c.toLowerCase()})`);
  const on = `var(--on-mana-${(s.colors[0] ?? 'c').toLowerCase()})`;
  if (a && b) return { background: `linear-gradient(135deg, ${a} 50%, ${b} 50%)`, color: on };
  return { background: a ?? 'var(--mana-c)', color: on };
}
</script>

<style scoped lang="scss">
.mana-cost {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 3px;
}

.mana-cost__sep {
  margin: 0 3px;
  color: var(--text-muted);
  font-size: 12px;
}

.mana-pip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 11px;
  font-size: 12px;
  font-weight: 800;
  line-height: 1;
}

.mana-pip--small {
  font-size: 9px;
  letter-spacing: -0.04em;
}
</style>
