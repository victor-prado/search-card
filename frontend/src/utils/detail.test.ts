import { describe, expect, it } from 'vitest';
import type { CardDetail } from '@/types/api';
import {
  cardImages,
  displayFaces,
  faceStats,
  hasTranslatedText,
  inLanguage,
  usesTranslatedImage,
} from './card-faces';
import { formatName, layoutLabel } from './format';
import { layoutChart, nearestPoint, niceTicks, priceChange } from './price-chart';

const base: CardDetail = {
  id: 'c1',
  oracleId: 'o1',
  layout: 'normal',
  name: 'Lightning Bolt',
  manaCost: '{R}',
  cmc: 1,
  typeLine: 'Instant',
  oracleText: 'Lightning Bolt deals 3 damage to any target.',
  power: null,
  toughness: null,
  loyalty: null,
  defense: null,
  colors: ['R'],
  colorIndicator: null,
  colorIdentity: ['R'],
  rarity: 'common',
  setCode: 'lea',
  releasedAt: '1993-08-05',
  imageUrl: 'https://img/bolt.jpg',
  artist: 'Christopher Rush',
  priceUsd: 1.1,
  priceBrl: 5.54,
  exchangeRate: { date: '2026-10-22', usdBrl: 5.0383 },
  updatedAt: null,
  legalities: { standard: 'not_legal', modern: 'legal' },
  faces: [],
  translations: {},
};

const face = (index: number, name: string, imageUrl: string | null = null) => ({
  index,
  name,
  manaCost: null,
  typeLine: null,
  oracleText: null,
  power: null,
  toughness: null,
  loyalty: null,
  defense: null,
  colors: null,
  colorIndicator: null,
  imageUrl,
});

describe('card faces', () => {
  it('shows a single-faced card as one unlabeled face with the card image', () => {
    expect(displayFaces(base)).toMatchObject([
      { label: null, name: 'Lightning Bolt', manaCost: '{R}' },
    ]);
    expect(cardImages(base)).toEqual([{ url: 'https://img/bolt.jpg', face: 0 }]);
  });

  it('labels double-faced cards and gives each face its image', () => {
    const delver: CardDetail = {
      ...base,
      layout: 'transform',
      imageUrl: 'https://img/front.jpg',
      faces: [
        face(0, 'Delver of Secrets', 'https://img/front.jpg'),
        face(1, 'Insectile Aberration', 'https://img/back.jpg'),
      ],
    };
    expect(displayFaces(delver).map((f) => f.label)).toEqual(['Frente', 'Verso']);
    expect(cardImages(delver)).toEqual([
      { url: 'https://img/front.jpg', face: 0 },
      { url: 'https://img/back.jpg', face: 1 },
    ]);
  });

  it('keeps one image for split and adventure cards', () => {
    const card: CardDetail = {
      ...base,
      layout: 'adventure',
      faces: [face(0, 'Bonecrusher Giant'), face(1, 'Stomp')],
    };
    expect(displayFaces(card).map((f) => f.label)).toEqual(['Carta', 'Aventura']);
    expect(cardImages(card)).toEqual([{ url: 'https://img/bolt.jpg', face: 0 }]);
  });

  it('formats power/toughness, loyalty and defense', () => {
    expect(faceStats({ power: '1+*', toughness: '2', loyalty: null, defense: null })).toBe('1+*/2');
    expect(faceStats({ power: null, toughness: null, loyalty: '3', defense: null })).toBe(
      'Lealdade 3',
    );
    expect(faceStats({ power: null, toughness: null, loyalty: null, defense: '5' })).toBe(
      'Defesa 5',
    );
    expect(faceStats({ power: null, toughness: null, loyalty: null, defense: null })).toBeNull();
  });

  it('names layouts and formats', () => {
    expect(layoutLabel('transform')).toBe('Transform · DFC');
    expect(layoutLabel('normal')).toBeNull();
    expect(layoutLabel('modal_dfc')).toBe('Modal · DFC');
    expect(layoutLabel('double_faced_token')).toBe('Double faced token');
    expect(formatName('paupercommander')).toBe('Pauper Commander');
    expect(formatName('newformat')).toBe('Newformat');
  });
});

describe('cards in Portuguese', () => {
  const raio = {
    printedName: 'Raio',
    printedTypeLine: 'Mágica Instantânea',
    printedText: 'Raio causa 3 pontos de dano a qualquer alvo.',
    faces: [],
    imageUrl: 'https://img/raio.jpg',
    artist: 'Outro Artista',
    setCode: 'clb',
    releasedAt: '2022-06-10',
  };

  it('replaces the printed fields and the image with its own artist', () => {
    const bolt = inLanguage({ ...base, translations: { pt: raio } }, 'pt');

    expect(bolt).toMatchObject({
      name: 'Raio',
      typeLine: 'Mágica Instantânea',
      oracleText: 'Raio causa 3 pontos de dano a qualquer alvo.',
      imageUrl: 'https://img/raio.jpg',
      artist: 'Outro Artista',
      // Never translated: cost, legality, price
      manaCost: '{R}',
      legalities: base.legalities,
      priceUsd: 1.1,
    });
    expect(displayFaces(bolt)[0]).toMatchObject({ name: 'Raio', oracleText: raio.printedText });
  });

  it('keeps the English image when the Portuguese one has no artist to credit, or is a placeholder', () => {
    const noArtist = { ...base, translations: { pt: { ...raio, artist: null } } };
    const placeholder = { ...base, translations: { pt: { ...raio, imageUrl: null } } };

    for (const card of [noArtist, placeholder]) {
      expect(usesTranslatedImage(card, 'pt')).toBe(false);
      expect(inLanguage(card, 'pt')).toMatchObject({
        name: 'Raio',
        imageUrl: base.imageUrl,
        artist: base.artist,
      });
    }
  });

  it('falls back to English field by field', () => {
    // The Portuguese Fire // Ice has only the names
    const fireIce: CardDetail = {
      ...base,
      name: 'Fire // Ice',
      layout: 'split',
      faces: [
        { ...face(0, 'Fire'), oracleText: 'Fire deals 2 damage…', typeLine: 'Instant' },
        { ...face(1, 'Ice'), oracleText: 'Tap target permanent.', typeLine: 'Instant' },
      ],
      translations: {
        pt: {
          ...raio,
          printedName: 'Fogo // Gelo',
          printedTypeLine: null,
          printedText: null,
          imageUrl: null,
          faces: [
            {
              index: 0,
              printedName: 'Fogo',
              printedTypeLine: null,
              printedText: null,
              imageUrl: null,
            },
            {
              index: 1,
              printedName: 'Gelo',
              printedTypeLine: null,
              printedText: null,
              imageUrl: null,
            },
          ],
        },
      },
    };

    expect(hasTranslatedText(fireIce, 'pt')).toBe(false);
    expect(displayFaces(inLanguage(fireIce, 'pt'))).toMatchObject([
      { name: 'Fogo', typeLine: 'Instant', oracleText: 'Fire deals 2 damage…' },
      { name: 'Gelo', typeLine: 'Instant', oracleText: 'Tap target permanent.' },
    ]);
  });

  it('flips between the Portuguese face images of a double-faced card', () => {
    const delver: CardDetail = {
      ...base,
      layout: 'transform',
      faces: [
        face(0, 'Delver of Secrets', 'https://img/front.jpg'),
        face(1, 'Insectile Aberration', 'https://img/back.jpg'),
      ],
      translations: {
        pt: {
          ...raio,
          printedName: 'Investigador de Segredos // Aberração Insetídea',
          imageUrl: 'https://img/frente-pt.jpg',
          faces: [
            {
              index: 0,
              printedName: 'Investigador de Segredos',
              printedTypeLine: null,
              printedText: 'No início…',
              imageUrl: 'https://img/frente-pt.jpg',
            },
            {
              index: 1,
              printedName: 'Aberração Insetídea',
              printedTypeLine: null,
              printedText: 'Voar',
              imageUrl: 'https://img/verso-pt.jpg',
            },
          ],
        },
      },
    };

    expect(cardImages(inLanguage(delver, 'pt'))).toEqual([
      { url: 'https://img/frente-pt.jpg', face: 0 },
      { url: 'https://img/verso-pt.jpg', face: 1 },
    ]);
    expect(displayFaces(inLanguage(delver, 'pt')).map((f) => f.label)).toEqual(['Frente', 'Verso']);
  });

  it('leaves a card without a translation as it is', () => {
    expect(inLanguage(base, 'pt')).toBe(base);
    expect(hasTranslatedText(base, 'pt')).toBe(false);
  });
});

describe('price chart', () => {
  const box = { width: 300, height: 100, padding: { top: 0, right: 0, bottom: 0, left: 0 } };

  it('picks round ticks, and a band around a flat series', () => {
    expect(niceTicks(0.18, 0.24)).toEqual([0.15, 0.2, 0.25]);
    expect(niceTicks(1.5, 1.5)).toEqual([1.2, 1.4, 1.6, 1.8]);
    expect(niceTicks(0.001, 120)).toEqual([0, 100, 200]);
  });

  it('places points on the whole period, so a short history starts mid-chart', () => {
    const layout = layoutChart(
      [
        { date: '2026-10-06', priceUsd: 1, priceBrl: null },
        { date: '2026-10-07', priceUsd: 2, priceBrl: null },
      ],
      box,
      3,
      '2026-10-07',
    );
    expect(layout.points.map((p) => [p.x, p.y])).toEqual([
      [150, 100],
      [300, 0],
    ]);
    expect(layout.segments).toEqual(['150,100 300,0']);
  });

  it('breaks the line where a day has no price', () => {
    const layout = layoutChart(
      [
        { date: '2026-10-01', priceUsd: 1, priceBrl: null },
        { date: '2026-10-02', priceUsd: 1.2, priceBrl: null },
        { date: '2026-10-03', priceUsd: null, priceBrl: null },
        { date: '2026-10-04', priceUsd: 1.1, priceBrl: null },
      ],
      box,
      4,
      '2026-10-04',
    );
    expect(layout.segments).toHaveLength(2);
    expect(layout.points).toHaveLength(3);
  });

  it('handles one point and no data', () => {
    expect(
      layoutChart([{ date: '2026-10-07', priceUsd: 0.33, priceBrl: null }], box, 90, '2026-10-07')
        .points[0],
    ).toMatchObject({ x: 300 });
    expect(layoutChart([], box, 90, '2026-10-07')).toEqual({
      points: [],
      segments: [],
      yTicks: [],
    });
  });

  it('draws the line in reais when asked', () => {
    const layout = layoutChart(
      [
        { date: '2026-10-06', priceUsd: 1, priceBrl: 5 },
        { date: '2026-10-07', priceUsd: 1, priceBrl: 6 },
      ],
      box,
      2,
      '2026-10-07',
      'BRL',
    );
    expect(layout.points.map((p) => p.price)).toEqual([5, 6]);
    expect(layout.yTicks.map((t) => t.value)).toContain(6);
    expect(
      priceChange(
        [
          { date: 'a', priceUsd: 1, priceBrl: 5 },
          { date: 'b', priceUsd: 1, priceBrl: 6 },
        ],
        'BRL',
      ),
    ).toBeCloseTo(0.2);
  });

  it('snaps to the nearest point and computes the change', () => {
    const pts = [{ x: 0 }, { x: 50 }, { x: 100 }].map((p, i) => ({
      ...p,
      y: 0,
      price: i,
      date: '',
    }));
    expect(nearestPoint(pts, 70)).toBe(1);
    expect(nearestPoint([], 70)).toBe(-1);
    expect(
      priceChange([
        { date: 'a', priceUsd: 2, priceBrl: null },
        { date: 'b', priceUsd: null, priceBrl: null },
        { date: 'c', priceUsd: 3, priceBrl: null },
      ]),
    ).toBe(0.5);
    expect(priceChange([{ date: 'a', priceUsd: 2, priceBrl: null }])).toBeNull();
  });
});
