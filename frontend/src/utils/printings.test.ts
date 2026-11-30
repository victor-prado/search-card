import { describe, expect, it } from 'vitest';
import type { CardDetail, CardPrinting } from '@/types/api';
import {
  filterPrintings,
  findPrinting,
  printingLine,
  printingParam,
  printingPosition,
  sortPrintings,
  withPrinting,
} from './printings';

const printing = (
  setCode: string,
  collectorNumber: string,
  over: Partial<CardPrinting> = {},
): CardPrinting => ({
  id: `${setCode}-${collectorNumber}-id`,
  setCode,
  setName: setCode.toUpperCase(),
  collectorNumber,
  lang: 'en',
  releasedAt: '2021-09-24',
  rarity: 'common',
  imageUrl: `https://img/${setCode}.jpg`,
  faces: [],
  artist: 'Artist',
  priceUsd: 1,
  priceBrl: 5,
  inPortuguese: false,
  representative: false,
  ...over,
});

const mid = printing('mid', '47', {
  setName: 'Innistrad: Caçada à Meia-Noite',
  inPortuguese: true,
  priceBrl: 1.54,
});
const promo = printing('plst', 'UMA-225', { setName: 'The List', priceBrl: null, priceUsd: null });
const isd = printing('isd', '51', {
  setName: 'Innistrad',
  releasedAt: '2011-09-30',
  priceBrl: 1.82,
  representative: true,
});

describe('printings', () => {
  it('names a printing in the URL by set and number, and finds it back', () => {
    expect(printingParam(mid)).toBe('mid-47');
    expect(printingParam(promo)).toBe('plst-UMA-225');
    expect(findPrinting([mid, promo, isd], 'plst-UMA-225')).toBe(promo);
    expect(findPrinting([mid, promo, isd], 'xyz-1')).toBeNull();
    expect(findPrinting([mid], undefined)).toBeNull();
  });

  it('sorts by price with the ones without a price at the end, keeping the newest order otherwise', () => {
    expect(sortPrintings([mid, promo, isd], 'newest')).toEqual([mid, promo, isd]);
    expect(sortPrintings([promo, isd, mid], 'cheapest')).toEqual([mid, isd, promo]);
  });

  it('filters by set name, code, year or number without accents, and by Portuguese', () => {
    const all = [mid, promo, isd];
    expect(filterPrintings(all, 'cacada', false)).toEqual([mid]);
    expect(filterPrintings(all, 'innistrad', false)).toEqual([mid, isd]);
    expect(filterPrintings(all, '2011', false)).toEqual([isd]);
    expect(filterPrintings(all, 'uma-225', false)).toEqual([promo]);
    expect(filterPrintings(all, 'innistrad 2021', false)).toEqual([mid]);
    expect(filterPrintings(all, '', true)).toEqual([mid]);
    expect(filterPrintings(all, '  ', false)).toEqual(all);
  });

  it('buckets the position of the chosen printing', () => {
    expect([0, 1, 4, 5, 19, 20, 400].map(printingPosition)).toEqual([
      '1',
      '2-5',
      '2-5',
      '6-20',
      '6-20',
      '21+',
      '21+',
    ]);
  });

  it('writes the set code and the year', () => {
    expect(printingLine('mid', '2021-09-24')).toBe('MID · 2021');
    expect(printingLine(null, null)).toBe('');
  });

  describe('withPrinting', () => {
    const card = {
      id: 'isd-51-id',
      layout: 'transform',
      imageUrl: 'https://img/isd-front.jpg',
      artist: 'Nils Hamm',
      setCode: 'isd',
      setName: 'Innistrad',
      releasedAt: '2011-09-30',
      priceUsd: 0.33,
      priceBrl: 1.82,
      oracleText: 'text',
      faces: [
        { index: 0, name: 'Delver of Secrets', imageUrl: 'https://img/isd-front.jpg' },
        { index: 1, name: 'Insectile Aberration', imageUrl: 'https://img/isd-back.jpg' },
      ],
    } as unknown as CardDetail;

    it('takes the image of each face, the artist, the set and the price; the text stays', () => {
      const shown = withPrinting(
        card,
        printing('mid', '47', {
          imageUrl: 'https://img/mid-front.jpg',
          artist: 'Front Artist',
          priceUsd: 0.28,
          priceBrl: 1.54,
          faces: [
            { index: 0, imageUrl: 'https://img/mid-front.jpg', artist: 'Front Artist' },
            { index: 1, imageUrl: 'https://img/mid-back.jpg', artist: 'Back Artist' },
          ],
        }),
      );

      expect(shown).toMatchObject({
        imageUrl: 'https://img/mid-front.jpg',
        artist: 'Front Artist',
        setCode: 'mid',
        priceUsd: 0.28,
        priceBrl: 1.54,
        oracleText: 'text',
      });
      expect(shown.faces.map((f) => [f.name, f.imageUrl])).toEqual([
        ['Delver of Secrets', 'https://img/mid-front.jpg'],
        ['Insectile Aberration', 'https://img/mid-back.jpg'],
      ]);
    });

    it('drops the face images when the printing has only one image', () => {
      const shown = withPrinting(
        card,
        printing('pmid', '47s', { imageUrl: 'https://img/promo.jpg', priceBrl: null }),
      );

      expect(shown.imageUrl).toBe('https://img/promo.jpg');
      expect(shown.faces.map((f) => f.imageUrl)).toEqual([null, null]);
      expect(shown.priceBrl).toBeNull();
    });
  });
});
