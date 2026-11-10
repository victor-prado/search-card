<template>
  <!-- Mockup "Carregando": the drop with a sun arc spinning around it, what is being looked for, and the results as a skeleton -->
  <div class="search-loading">
    <div class="search-loading__status" role="status">
      <span class="search-loading__mark" aria-hidden="true">
        <!-- The ring and the arc are drawn here, so the arc can stop with prefers-reduced-motion -->
        <svg width="64" height="64" viewBox="0 0 120 120" class="search-loading__arc">
          <circle
            cx="60"
            cy="60"
            r="52"
            fill="none"
            stroke="var(--surface-active)"
            stroke-width="6"
          />
          <circle
            cx="60"
            cy="60"
            r="52"
            fill="none"
            stroke="var(--sun)"
            stroke-width="6"
            stroke-linecap="round"
            stroke-dasharray="80 247"
            class="search-loading__spin"
          />
        </svg>
        <img
          :src="gota"
          alt=""
          width="40"
          height="42"
          class="search-loading__drop"
          draggable="false"
        />
      </span>
      <div class="search-loading__text">
        <span class="search-loading__title font-display">Procurando…</span>
        <span class="search-loading__summary">{{ summary }}</span>
      </div>
    </div>

    <div v-if="!compact" class="skeleton-table" aria-hidden="true">
      <div v-for="(w, i) in WIDTHS" :key="i" class="skeleton-table__row" :style="fade(i)">
        <span class="bone bone--thumb"></span>
        <span class="skeleton-table__name">
          <span class="bone bone--title" :style="{ width: `${w[0]}%` }"></span>
          <span class="bone bone--line" :style="{ width: `${w[1]}%` }"></span>
        </span>
        <span class="bone bone--line" style="width: 70%"></span>
        <span class="bone bone--line" style="width: 60%"></span>
        <span class="bone bone--line skeleton-table__price"></span>
      </div>
    </div>

    <ul v-else class="skeleton-list" aria-hidden="true">
      <li
        v-for="(w, i) in WIDTHS.slice(0, 4)"
        :key="i"
        class="skeleton-list__card"
        :style="fade(i)"
      >
        <span class="bone bone--thumb bone--thumb-lg"></span>
        <span class="skeleton-list__text">
          <span class="bone bone--title" :style="{ width: `${w[0]}%` }"></span>
          <span class="bone bone--line" :style="{ width: `${w[1]}%` }"></span>
          <span class="bone bone--line" :style="{ width: `${w[2]}%` }"></span>
        </span>
      </li>
    </ul>
  </div>
</template>

<script setup lang="ts">
import gota from '@/assets/marca/gota-gravada.svg';

/** Shown while a new search loads; paging and refining keep the old results dimmed instead. */
defineProps<{ summary: string; compact?: boolean }>();

// Line widths per row (title, type, extra), so the skeleton doesn't look like a grid
const WIDTHS: readonly (readonly [number, number, number])[] = [
  [70, 50, 30],
  [55, 60, 25],
  [75, 45, 35],
  [60, 55, 28],
  [65, 40, 32],
  [50, 58, 26],
];

/** Fades out downwards, as in the mockup. */
function fade(i: number) {
  return { opacity: Math.max(0.3, 1 - i * 0.18) };
}
</script>

<style scoped lang="scss">
.search-loading {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.search-loading__status {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  background: var(--surface);
  border-radius: var(--radius-lg);
}

.search-loading__mark {
  position: relative;
  flex: none;
  width: 64px;
  height: 64px;

  img,
  svg {
    display: block;
  }
}

// The drop at 0.7 of its size in the middle of the ring, as in the mockup (gota-gravada.svg centers it at 50% / 52%)
.search-loading__drop {
  position: absolute;
  left: 12px;
  top: 10px;
}

.search-loading__spin {
  transform-box: view-box;
  transform-origin: 60px 60px;
  animation: arc-spin 1.4s linear infinite;
}

.search-loading__text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.search-loading__title {
  font-size: 17px;
  font-weight: 800;
}

.search-loading__summary {
  font-size: 14px;
  color: var(--text-secondary);
}

// ─── skeleton ───

.bone {
  display: block;
  height: 10px;
  border-radius: 5px;
  background: var(--surface-hover);
  animation: bone-pulse 1.4s ease-in-out infinite;
}

.bone--title {
  height: 14px;
  border-radius: 7px;
  background: var(--divider);
}

.bone--thumb {
  width: 38px;
  height: 53px;
  border-radius: 5px;
  background: var(--divider);
}

.bone--thumb-lg {
  flex: none;
  width: 50px;
  height: 70px;
}

.skeleton-table {
  background: var(--surface);
  border-radius: var(--radius-lg);
  padding: 8px 0;
}

.skeleton-table__row {
  display: grid;
  grid-template-columns: 38px minmax(0, 1fr) 120px 110px 100px;
  gap: 12px;
  align-items: center;
  padding: 10px 20px;

  & + & {
    border-top: 1px solid var(--divider);
  }
}

.skeleton-table__name {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.skeleton-table__price {
  justify-self: end;
  width: 48px;
}

.skeleton-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.skeleton-list__card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  background: var(--surface);
  border-radius: 16px;
}

.skeleton-list__text {
  display: flex;
  flex-direction: column;
  flex: 1;
  gap: 8px;
}

@keyframes bone-pulse {
  50% {
    filter: brightness(0.96);
  }
}

@keyframes arc-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bone,
  .search-loading__spin {
    animation: none;
  }
}
</style>
