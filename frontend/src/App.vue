<template>
  <router-view />
</template>

<script setup lang="ts">
import { isStaging, STAGING_TITLE_PREFIX } from '@/utils/environment';

// Before any page reads the base title (the detail and "Sobre" pages build theirs on it)
if (isStaging) document.title = STAGING_TITLE_PREFIX + document.title;
</script>
