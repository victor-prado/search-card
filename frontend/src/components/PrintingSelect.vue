<template>
  <!-- "Impressão" (proposal 015, mockup "Impressões"): the printing shown, under the image; opens the
       list of every printing — a menu under it on desktops, a bottom sheet on phones and tablets -->
  <div class="pselect">
    <span :id="`${uid}-label`" class="pselect__label">
      Impressão <span class="pselect__count">· {{ countLabel }}</span>
    </span>
    <button
      ref="trigger"
      type="button"
      class="pselect__trigger"
      :class="{ 'pselect__trigger--open': open }"
      aria-haspopup="listbox"
      :aria-expanded="open"
      :aria-labelledby="`${uid}-label ${uid}-value`"
      @click="toggle"
    >
      <CardThumb :image-url="thumbUrl" alt="" :width="30" />
      <span :id="`${uid}-value`" class="pselect__value">
        <span class="pselect__name">{{ title }}</span>
        <span v-if="line" class="pselect__line tabular-nums">{{ line }}</span>
      </span>
      <svg
        class="pselect__arrow"
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2.6"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
      >
        <path d="M6 9l6 6 6-6" />
      </svg>

      <q-menu
        v-if="isDesktop"
        v-model="open"
        fit
        no-parent-event
        anchor="bottom left"
        self="top left"
        :offset="[0, 6]"
        class="pselect__menu"
        @show="menuList?.focus()"
      >
        <PrintingList
          ref="menuList"
          :printings="printings"
          :loading="loading"
          :failed="failed"
          :current-id="currentId"
          variant="menu"
          @select="onSelect"
          @retry="emit('retry')"
          @close="open = false"
        />
      </q-menu>
    </button>

    <q-dialog v-if="!isDesktop" v-model="open" position="bottom">
      <div class="pselect__sheet">
        <div class="pselect__grip" aria-hidden="true"></div>
        <div class="pselect__sheet-head">
          <h2 :id="`${uid}-sheet-title`" class="pselect__sheet-title font-display">
            Impressão <span class="pselect__count">· {{ count }}</span>
          </h2>
          <button
            type="button"
            class="pselect__close"
            aria-label="Fechar impressões"
            @click="open = false"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2.2"
              stroke-linecap="round"
              aria-hidden="true"
            >
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>
        <PrintingList
          :printings="printings"
          :loading="loading"
          :failed="failed"
          :current-id="currentId"
          variant="sheet"
          class="pselect__sheet-list"
          @select="onSelect"
          @retry="emit('retry')"
          @close="open = false"
        />
      </div>
    </q-dialog>
  </div>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, ref, useId } from 'vue';
import CardThumb from '@/components/CardThumb.vue';
import PrintingList from '@/components/PrintingList.vue';
import type { CardPrinting } from '@/types/api';
import type { PrintingSort } from '@/utils/printings';

/**
 * The closed combobox shows [title] and [line] (the page works them out: the printing chosen, the
 * Portuguese one or the representative one). The list is only asked for when it first opens ([open]
 * event), so the detail page stays as light as before (principle 5).
 */
const props = defineProps<{
  count: number;
  title: string;
  line: string;
  thumbUrl: string | null;
  printings: readonly CardPrinting[] | null;
  loading: boolean;
  failed: boolean;
  /** The printing shown now (✓ in the list); null when none of them is. */
  currentId: string | null;
}>();
const emit = defineEmits<{
  open: [];
  select: [printing: CardPrinting, index: number, sort: PrintingSort, portugueseOnly: boolean];
  retry: [];
}>();

const $q = useQuasar();
const isDesktop = computed(() => $q.screen.gt.sm);
const uid = useId();
const open = ref(false);
const trigger = ref<HTMLButtonElement>();
const menuList = ref<InstanceType<typeof PrintingList>>();

const countLabel = computed(() => (props.count === 1 ? '1 no total' : `${props.count} no total`));

function toggle() {
  open.value = !open.value;
  if (open.value) emit('open');
}

function onSelect(printing: CardPrinting, index: number, sort: PrintingSort, ptOnly: boolean) {
  open.value = false;
  emit('select', printing, index, sort, ptOnly);
  trigger.value?.focus();
}
</script>

<style scoped lang="scss">
.pselect {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-self: stretch;
}

.pselect__label {
  font-size: 13px;
  font-weight: 800;
  color: var(--text-secondary);
}

.pselect__count {
  font-weight: 600;
}

.pselect__trigger {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 56px;
  padding: 6px 12px 6px 8px;
  border: 2px solid var(--border);
  border-radius: 14px;
  background: var(--surface);
  color: var(--text);
  font: inherit;
  text-align: left;
  cursor: pointer;

  &:hover {
    border-color: var(--border-strong);
  }

  &--open {
    border-color: var(--brand);
    box-shadow: 0 0 0 3px var(--focus-ring);
  }
}

.pselect__value {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.pselect__name {
  overflow: hidden;
  font-size: 15px;
  font-weight: 800;
  line-height: 1.25;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.pselect__line {
  font-size: 13px;
  color: var(--text-secondary);
}

.pselect__arrow {
  flex: none;
  color: var(--accent);
  transition: transform 0.15s;

  .pselect__trigger--open & {
    transform: rotate(180deg);
  }
}

.pselect__sheet {
  display: flex;
  flex-direction: column;
  width: 100%;
  max-height: 92vh;
  background: var(--surface);
  color: var(--text);
  border-radius: 22px 22px 0 0;
}

.pselect__grip {
  width: 44px;
  height: 5px;
  margin: 10px auto 0;
  border-radius: var(--radius-pill);
  background: #d0e1d8;
}

.pselect__sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px 8px 16px;
}

.pselect__sheet-title {
  margin: 0;
  font-size: 22px;
  line-height: 1.2;
}

.pselect__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border: 0;
  border-radius: 22px;
  background: var(--bg);
  color: var(--text);
  cursor: pointer;
}

.pselect__sheet-list {
  flex: 1;
  overflow: hidden;
}

@media (prefers-reduced-motion: reduce) {
  .pselect__arrow {
    transition: none;
  }
}
</style>

<style lang="scss">
// QMenu renders in the body, outside this component's scoped styles
.pselect__menu {
  padding: 8px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 16px;
  box-shadow: 0 14px 36px rgba(15, 42, 36, 0.18);
}
</style>
