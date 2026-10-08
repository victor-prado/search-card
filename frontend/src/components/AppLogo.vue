<template>
  <!-- The mockup's mark: a card outline with a diamond -->
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.8"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <rect x="5" y="2.5" width="14" height="19" rx="2" />
    <path d="M12 7l3 5-3 5-3-5z" />
  </svg>
</template>

<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 28 });
</script>
