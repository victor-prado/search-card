<template>
  <q-page class="about">
    <a :href="back.href.value" class="about__back" @click.prevent="back.goBack">
      <svg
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
        <path d="M15 5l-7 7 7 7" />
      </svg>
      Voltar para a busca
    </a>

    <div class="about__card about__intro">
      <img
        :src="simbolo"
        alt="Símbolo do Mana Bem: uma gota com um sinal de certo e as cinco cores"
        :width="isPhone ? 124 : 150"
        :height="isPhone ? 124 : 150"
        class="about__symbol"
        draggable="false"
      />
      <div class="about__intro-text">
        <h1 class="about__title font-display">Sobre o Mana Bem</h1>
        <p class="about__tagline font-display">Pra você mandar bem no Magic.</p>
        <p class="about__lead">
          O Mana Bem é um jeito rápido e sem complicação de consultar cartas de Magic: The
          Gathering. Sem anúncio e sem cadastro: é só buscar.
        </p>
      </div>
    </div>

    <section class="about__card" aria-labelledby="about-features">
      <h2 id="about-features" class="about__heading font-display">O que dá pra fazer</h2>
      <ul class="about__features">
        <li>
          <span class="about__icon">
            <svg v-bind="ICON">
              <circle cx="11" cy="11" r="7" />
              <path d="M20 20l-3.5-3.5" />
            </svg>
          </span>
          <span>
            <strong>Buscar qualquer carta</strong> pelo nome (pode errar a grafia, a gente entende)
            ou por um trecho do texto, como “draw a card”.
          </span>
        </li>
        <li>
          <span class="about__icon">
            <svg v-bind="ICON"><path d="M4 6h16M7 12h10M10 18h4" /></svg>
          </span>
          <span>
            <strong>Filtrar</strong> por cor, tipo, valor de mana, raridade e formato. Dá até para
            ver o que cabe no seu deck de Commander.
          </span>
        </li>
        <li>
          <span class="about__icon">
            <svg v-bind="ICON">
              <rect x="5" y="3" width="14" height="18" rx="2" />
              <path d="M8 8h8M8 12h8M8 16h5" />
            </svg>
          </span>
          <span>
            <strong>Ver tudo de uma carta num lugar só:</strong> texto, as duas faces quando a carta
            tem verso, legalidade em cada formato e o preço estimado.
          </span>
        </li>
      </ul>
    </section>

    <section class="about__card" aria-labelledby="about-symbol">
      <h2 id="about-symbol" class="about__heading font-display">Por que uma gota com um certo?</h2>
      <p>
        O símbolo do Mana Bem é uma gota de mana com um sinal de certo: é o "manda bem" em forma de
        desenho. Embaixo, <strong>as cinco cores do Magic</strong>, na ordem da roda, como uma nota
        de cinco estrelas. A gota é verde de mata, com o amarelo do sol nos detalhes.
      </p>
      <ul class="about__colors">
        <li v-for="c in COLORS" :key="c.color" class="about__color">
          <ManaDot :color="c.color" :size="20" />
          {{ c.name }}
        </li>
      </ul>
    </section>

    <section class="about__card about__card--beta" aria-labelledby="about-beta">
      <h2 id="about-beta" class="about__heading font-display">Estamos em beta</h2>
      <p>
        O Mana Bem ainda está crescendo. Algumas coisas podem mudar, e você pode encontrar um
        problema ou outro pelo caminho. Achou algo estranho ou tem uma ideia? Conta pra gente: cada
        relato ajuda o Mana Bem a melhorar.
      </p>
      <button type="button" class="about__feedback" @click="feedback.open">
        <FeedbackIcon />
        Opine
      </button>
    </section>

    <section class="about__card" aria-labelledby="about-data">
      <h2 id="about-data" class="about__heading font-display">De onde vêm os dados</h2>
      <p>
        Os dados e as imagens das cartas vêm do
        <a href="https://scryfall.com" target="_blank" rel="noopener" class="about__strong-link"
          >Scryfall</a
        >
        e são atualizados uma vez por dia. Os preços são <strong>estimativas</strong> do mercado
        americano (TCGplayer) para uma impressão de referência de cada carta, convertidas para reais
        pela cotação do dólar do Banco Central. Servem para ter uma ideia do valor: nas lojas
        brasileiras pode ser diferente, e não são preço de venda. As notas de regras de cada carta
        são da Wizards of the Coast, também pelo Scryfall, e ficam em inglês, como ela publica.
      </p>
      <!-- Tournament decks (propostas 016 e 017) -->
      <p>
        Os decks de torneio vêm das listas que o Magic Online publica no site dele, de Pauper e
        Modern, e, os de Commander competitivo (cEDH), do
        <a href="https://topdeck.gg" target="_blank" rel="noopener">TopDeck.gg</a>, de torneios com
        16 ou mais jogadores; sem o nome de quem jogou.
      </p>
      <!-- Usage metrics (proposals 003 and 008): what the app counts, said plainly -->
      <p>
        Para saber se o app está ajudando e onde melhorar, ele conta visitas e buscas: só totais,
        sem cookie, sem login e sem nada que identifique você.
      </p>
    </section>

    <section class="about__card" aria-labelledby="about-author">
      <h2 id="about-author" class="about__heading font-display">Quem faz</h2>
      <div class="about__author">
        <img
          :src="authorPhoto"
          alt="Victor Prado"
          :width="isPhone ? 60 : 72"
          :height="isPhone ? 60 : 72"
          class="about__photo"
        />
        <p>Feito por <strong>Victor Prado</strong>, jogador de Magic, no Brasil.</p>
      </div>
    </section>

    <section class="about__card" aria-labelledby="about-thanks">
      <h2 id="about-thanks" class="about__heading font-display">Agradecimentos</h2>
      <template v-if="thanks.length">
        <p>
          Valeu a todo mundo que ajudou o Mana Bem no beta com ideias, problemas encontrados e
          elogios:
        </p>
        <ul class="about__thanks">
          <li v-for="name in thanks" :key="name">{{ name }}</li>
        </ul>
        <p class="about__thanks-note">
          Quer tirar seu nome daqui? Mande um recado pelo Opine pedindo.
        </p>
      </template>
      <p v-else>
        Valeu a todo mundo que está ajudando o Mana Bem no beta com ideias, problemas encontrados e
        elogios! Quem deixar o nome junto com o feedback pode aparecer aqui.
      </p>
    </section>

    <p class="about__legal">
      <em>
        O Mana Bem é Conteúdo de Fãs não oficial, permitido pela Política de Conteúdo de Fãs. Não é
        aprovado nem endossado pela Wizards. Partes dos materiais utilizados são propriedade da
        Wizards of the Coast. ©Wizards of the Coast LLC.
      </em>
    </p>
  </q-page>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, onBeforeUnmount, ref } from 'vue';
import authorPhoto from '@/assets/autor.jpg';
import simbolo from '@/assets/marca/simbolo.svg';
import FeedbackIcon from '@/components/FeedbackIcon.vue';
import ManaDot from '@/components/ManaDot.vue';
import { useBackToSearch } from '@/composables/back-to-search';
import { useFeedbackDialog } from '@/composables/feedback-dialog';
import { feedbackApi } from '@/services/api';
import type { ColorFilterValue } from '@/types/api';

/**
 * The "Sobre" page (mockup "Sobre — desktop" and "Sobre — mobile"): what the app does, the symbol
 * and its five colors, the beta notice, where the data comes from, who makes it and the thanks to whoever gave
 * feedback.
 */
const $q = useQuasar();
const isPhone = computed(() => $q.screen.xs);
const back = useBackToSearch();
const feedback = useFeedbackDialog();

const ICON = {
  width: 20,
  height: 20,
  viewBox: '0 0 24 24',
  fill: 'none',
  stroke: 'currentColor',
  'stroke-width': 2.2,
  'stroke-linecap': 'round',
  'stroke-linejoin': 'round',
  'aria-hidden': 'true',
} as const;

// The five colors as dots, in the order of the color wheel (docs/marca/README.md)
const COLORS: { color: Exclude<ColorFilterValue, 'C'>; name: string }[] = [
  { color: 'W', name: 'Branco' },
  { color: 'U', name: 'Azul' },
  { color: 'B', name: 'Preto' },
  { color: 'R', name: 'Vermelho' },
  { color: 'G', name: 'Verde' },
];

// Names of whoever gave feedback, approved by hand to appear here. Until they arrive, or if the
// API fails, the section just says how to get a name in it: the rest of the page doesn't depend on it
const thanks = ref<string[]>([]);
const thanksRequest = new AbortController();
feedbackApi
  .thanks({ signal: thanksRequest.signal })
  .then((names) => (thanks.value = names))
  .catch(() => {});

const baseTitle = document.title;
document.title = `Sobre · ${baseTitle}`;
onBeforeUnmount(() => {
  thanksRequest.abort();
  document.title = baseTitle;
});
</script>

<style scoped lang="scss">
.about {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 880px;
  margin: 0 auto;
  padding: 24px 24px 56px;

  p {
    margin: 0;
    font-size: 17px;
    line-height: 1.6;
  }

  @media (max-width: 599px) {
    gap: 14px;
    padding: 16px 16px 28px;

    p {
      font-size: 15px;
    }
  }
}

.about__back {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;
}

.about__card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 28px 32px;
  background: var(--surface);
  border-radius: 20px;

  @media (max-width: 599px) {
    padding: 18px;
  }
}

.about__card--beta {
  background: var(--tip-bg);
}

.about__intro {
  flex-direction: row;
  align-items: center;
  gap: 28px;

  @media (max-width: 599px) {
    flex-direction: column;
    gap: 12px;
    text-align: center;
  }
}

.about__symbol {
  display: block;
  flex: none;
}

.about__intro-text {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.about__title {
  margin: 0;
  font-size: 38px;
  line-height: 1.05;

  @media (max-width: 599px) {
    font-size: 26px;
  }
}

.about .about__tagline {
  color: var(--accent);
  font-size: 22px;
  font-weight: 700; // lighter than the title, as in the mockup
  line-height: 1.3;

  @media (max-width: 599px) {
    font-size: 18px;
  }
}

.about .about__lead {
  color: var(--text-secondary);
}

.about__heading {
  margin: 0;
  font-size: 22px;
  line-height: 1.2;

  @media (max-width: 599px) {
    font-size: 18px;
  }
}

.about__features {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    display: flex;
    align-items: flex-start;
    gap: 12px;
    font-size: 17px;
    line-height: 1.55;

    @media (max-width: 599px) {
      font-size: 15px;
    }
  }
}

.about__icon {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: #e8f5ee;
  color: var(--accent);
}

.about__colors {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.about__color {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px 5px 8px;
  border-radius: var(--radius-pill);
  background: var(--bg);
  font-size: 15px;
  font-weight: 700;

  @media (max-width: 599px) {
    font-size: 13px;
  }
}

.about__feedback {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 48px;
  padding: 0 18px;
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--accent);
  color: var(--on-accent);
  font: 800 16px var(--font-sans);
  cursor: pointer;

  &:hover {
    background: var(--ink);
  }
}

.about__strong-link {
  font-weight: 800;
}

.about__author {
  display: flex;
  align-items: center;
  gap: 16px;
}

.about__photo {
  flex: none;
  object-fit: cover;
  border: 3px solid #e8f5ee;
  border-radius: 50%;
}

.about__thanks {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    padding: 6px 14px;
    border-radius: var(--radius-pill);
    background: #e8f5ee;
    color: var(--accent);
    font-size: 15px;
    font-weight: 800;

    @media (max-width: 599px) {
      font-size: 14px;
    }
  }
}

.about .about__thanks-note {
  font-size: 15px;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 14px;
  }
}

.about .about__legal {
  margin: 4px 4px 0;
  font-size: 14px;
  line-height: 1.55;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 12px;
  }
}
</style>
