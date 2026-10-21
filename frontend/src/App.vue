<template>
  <router-view />
</template>

<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue';
import { clientEvent, searchTracker, usage } from '@/services/api/usage';
import { isStaging, STAGING_TITLE_PREFIX } from '@/utils/environment';

// Before any page reads the base title (the detail and "Sobre" pages build theirs on it)
if (isStaging) document.title = STAGING_TITLE_PREFIX + document.title;

// Usage metrics (proposals 003 and 008): the daily visit, and what is queued goes out when the page hides
function onHide() {
  if (document.visibilityState !== 'hidden') return;
  searchTracker.left();
  usage.flush(true);
}
onMounted(() => {
  usage.reportVisit([clientEvent()]);
  document.addEventListener('visibilitychange', onHide);
});
onUnmounted(() => document.removeEventListener('visibilitychange', onHide));
</script>
