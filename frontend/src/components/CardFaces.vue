<template>
  <div class="faces" :class="{ 'faces--single': faces.length === 1 }">
    <article
      v-for="(face, i) in shownFaces"
      :key="i"
      class="face cantoneiras"
      :class="{ 'face--shown filete': highlight === i }"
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
      <!-- One face: the page shows its type line under the title, as in the mockup -->
      <div v-if="face.typeLine && faces.length > 1" class="face__type">{{ face.typeLine }}</div>
      <p v-if="face.oracleText" class="face__text"><CardText :text="face.oracleText" /></p>
      <div v-if="faceStats(face)" class="face__stats tabular-nums">{{ faceStats(face) }}</div>
    </article>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import CardText from '@/components/CardText.vue';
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

/** A single face with neither rules text nor stats (a vanilla land…) would be an empty panel. */
const shownFaces = computed(() =>
  faces.value.length === 1 && !faces.value[0]!.oracleText && !faceStats(faces.value[0]!)
    ? []
    : faces.value,
);

function indicator(face: { colorIndicator?: Color[] | null }) {
  return face.colorIndicator?.length ? colorIndicatorIcon(face.colorIndicator) : null;
}
</script>

<style scoped lang="scss">
.faces {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;

  // Small screens, and the detail in three columns, where the text column is narrow (proposal 015):
  // one face under the other
  @media (max-width: 767px), (min-width: $detail-columns) {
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
  gap: 8px;
  padding: 18px;
  background: var(--surface);
  border: 2px solid var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px;
  }
}

.faces--single .face {
  border-color: transparent;
}

.face--shown {
  border-color: var(--brand);

  .face__label {
    color: var(--accent);
  }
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
  letter-spacing: 1px;
}

.face__indicator {
  font-size: 12px;
  color: var(--text-muted);
}

.face__name {
  margin: 0;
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
  margin: 0;
  font-size: 15px;
  line-height: 1.55;
  white-space: pre-line;

  .faces--single & {
    font-size: 16px;
  }
}

// Power/toughness, loyalty or defense in a little pill, bottom right
.face__stats {
  align-self: flex-end;
  margin-top: auto;
  padding: 2px 10px;
  border-radius: 8px;
  background: var(--bg);
  font-size: 15px;
  font-weight: 800;
}
</style>
