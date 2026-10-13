<template>
  <div class="faces" :class="{ 'faces--single': faces.length === 1 }">
    <article
      v-for="(face, i) in faces"
      :key="i"
      class="face"
      :class="{ 'face--shown': highlight === i }"
      :aria-label="face.label ? `${face.label}: ${face.name}` : undefined"
    >
      <div v-if="face.label" class="face__head">
        <span class="face__label">{{ face.label }}</span>
        <ManaCost v-if="face.manaCost" :cost="face.manaCost" />
        <!-- No cost: the color indicator printed on the card, with the official symbol -->
        <span v-else-if="indicator(face)" class="face__indicator">
          Indicador de cor
          <i
            class="ms"
            :class="indicator(face)"
            role="img"
            :aria-label="`Indicador de cor: ${colorList(face.colorIndicator ?? []).toLowerCase()}`"
          ></i>
        </span>
      </div>
      <h2 v-if="face.label" class="face__name">{{ face.name }}</h2>
      <div v-if="face.typeLine" class="face__type">{{ face.typeLine }}</div>
      <p v-if="face.oracleText" class="face__text">{{ face.oracleText }}</p>
      <div v-if="faceStats(face)" class="face__stats tabular-nums">{{ faceStats(face) }}</div>
    </article>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import ManaCost from '@/components/ManaCost.vue';
import type { CardDetail, Color } from '@/types/api';
import { displayFaces, faceStats } from '@/utils/card-faces';
import { colorList } from '@/utils/format';
import { colorIndicatorIcon } from '@/utils/mana';

/**
 * Rules text of each face (mockup: "Frente" / "Verso" panels). A single-faced card is one panel
 * without a heading — the page title already names it. `highlight` marks the face whose image is
 * shown (double-faced cards).
 */
const props = defineProps<{ card: CardDetail; highlight?: number | undefined }>();

const faces = computed(() => displayFaces(props.card));

function indicator(face: { colorIndicator?: Color[] | null }) {
  return face.colorIndicator?.length ? colorIndicatorIcon(face.colorIndicator) : null;
}
</script>

<style scoped lang="scss">
.faces {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;

  @media (max-width: 767px) {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }
}

.faces--single {
  grid-template-columns: minmax(0, 1fr);
}

.face {
  display: flex;
  flex-direction: column;
  padding: 20px;
  background: var(--surface);
  border: 2px solid var(--border);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px;
  }
}

.faces--single .face {
  border-color: transparent;
}

.face--shown {
  border-color: var(--accent);
}

.face__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  min-height: 22px;
}

.face__label {
  font-size: 12px;
  font-weight: 800;
  color: var(--text-secondary);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.face__indicator {
  font-size: 12px;
  color: var(--text-muted);
}

.face__name {
  margin: 6px 0 2px;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.35;
}

.face__type {
  font-size: 14px;
  color: var(--text-secondary);
}

.faces--single .face__type {
  font-size: 15px;
}

.face__text {
  margin: 12px 0 0;
  font-size: 15px;
  white-space: pre-line;

  .faces--single & {
    font-size: 16px;
  }
}

.face__stats {
  margin-top: auto;
  padding-top: 12px;
  text-align: right;
  font-weight: 800;
}
</style>
