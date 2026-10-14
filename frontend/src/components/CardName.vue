<template>
  <!-- "Delver of Secrets // Insectile Aberration": the other faces dimmed -->
  <div class="card-name">
    {{ parts.front }}<span v-if="parts.back" class="card-name__back"> // {{ parts.back }}</span>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import { splitCardName } from '@/utils/format';

const props = defineProps<{ name: string }>();

const parts = computed(() => splitCardName(props.name));
</script>

<style scoped lang="scss">
.card-name {
  font-weight: 700;
}

.card-name__back {
  color: var(--text-secondary);
  font-weight: 400;
}
</style>
