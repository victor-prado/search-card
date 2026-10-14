<template>
  <!-- Bars growing or shrinking with an arrow (mockup): ascending ↑, descending ↓ -->
  <svg
    width="18"
    height="18"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="2.4"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <template v-if="dir === 'asc'">
      <path d="M3 6h5M3 12h8M3 18h11" />
      <path d="M19 19V5M16 8l3-3 3 3" />
    </template>
    <template v-else>
      <path d="M3 6h11M3 12h8M3 18h5" />
      <path d="M19 5v14M16 16l3 3 3-3" />
    </template>
  </svg>
</template>

<script setup lang="ts">
import type { SortDirection } from '@/types/api';

defineProps<{ dir: SortDirection }>();
</script>
