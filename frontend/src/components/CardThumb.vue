<template>
  <!-- Scryfall image as is: contained, never cropped (PRD §8) -->
  <img
    v-if="src && !failed"
    class="card-thumb"
    :style="size"
    :src="src"
    :alt="alt"
    loading="lazy"
    decoding="async"
    @error="failed = true"
  />
  <div v-else class="card-thumb card-thumb--empty" :style="size" aria-hidden="true"></div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { thumbnailUrl } from '@/utils/format';

const props = withDefaults(
  defineProps<{ imageUrl: string | null; alt: string; width?: number }>(),
  {
    width: 46,
  },
);

/** Magic cards are 63 × 88 mm. */
const size = computed(() => ({
  width: `${props.width}px`,
  height: `${Math.round((props.width * 88) / 63)}px`,
}));

const src = computed(() => thumbnailUrl(props.imageUrl));
const failed = ref(false);
watch(src, () => (failed.value = false));
</script>

<style scoped lang="scss">
.card-thumb {
  display: block;
  flex: 0 0 auto;
  border-radius: var(--radius-sm);
  object-fit: contain;
}

.card-thumb--empty {
  background: var(--surface-active);
  border: 1px solid var(--border);
}
</style>
