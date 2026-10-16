import type { CardDetail, CardFace, TranslationLang } from '@/types/api';
import { isDoubleFaced } from './format';

/** What a face panel of the detail page shows (a single-faced card becomes one face). */
export type DisplayFace = Omit<CardFace, 'index'> & {
  /** "Frente" / "Verso", "Carta" / "Aventura", "Face 2"…; null for a single-faced card. */
  label: string | null;
};

function faceLabel(layout: string, index: number): string {
  if (isDoubleFaced(layout)) return index === 0 ? 'Frente' : 'Verso';
  if (layout === 'adventure') return index === 0 ? 'Carta' : 'Aventura';
  if (layout === 'flip') return index === 0 ? 'Normal' : 'Invertida';
  return `Face ${index + 1}`;
}

/** The card's faces in order, or the card itself as its only face. */
export function displayFaces(card: CardDetail): DisplayFace[] {
  if (card.faces.length === 0) {
    const { name, manaCost, typeLine, oracleText, power, toughness, loyalty, defense } = card;
    const { colors, colorIndicator, imageUrl } = card;
    return [
      {
        label: null,
        name,
        manaCost,
        typeLine,
        oracleText,
        power,
        toughness,
        loyalty,
        defense,
        colors,
        colorIndicator,
        imageUrl,
      },
    ];
  }
  return card.faces.map(({ index, ...face }) => ({
    ...face,
    label: faceLabel(card.layout, index),
  }));
}

/**
 * The images to show: one per face for double-faced cards (the flip button switches them), else
 * the card's single image (split and adventure cards print every face on one side).
 */
export function cardImages(card: CardDetail): Array<{ url: string; face: number }> {
  const faceImages = card.faces
    .filter((f): f is CardFace & { imageUrl: string } => !!f.imageUrl)
    .map((f) => ({ url: f.imageUrl, face: f.index }));
  if (faceImages.length > 1) return faceImages;
  return card.imageUrl ? [{ url: card.imageUrl, face: 0 }] : faceImages;
}

/** `1/1`, `Lealdade 3` or `Defesa 5`; null when the face has none. */
export function faceStats(
  face: Pick<CardFace, 'power' | 'toughness' | 'loyalty' | 'defense'>,
): string | null {
  if (face.power != null || face.toughness != null)
    return `${face.power ?? '—'}/${face.toughness ?? '—'}`;
  if (face.loyalty != null) return `Lealdade ${face.loyalty}`;
  if (face.defense != null) return `Defesa ${face.defense}`;
  return null;
}

/**
 * The card as printed in `lang` (PRD §3.5), field by field: what the translation lacks stays in English
 * (the Portuguese Fire // Ice has only the names). Its image replaces the English one only with its own
 * artist, so the credit always matches the image (PRD §8). Cost, stats, legality and price never change.
 */
export function inLanguage(card: CardDetail, lang: TranslationLang): CardDetail {
  const t = card.translations[lang];
  if (!t) return card;
  const ownImage = usesTranslatedImage(card, lang);
  return {
    ...card,
    name: t.printedName ?? card.name,
    typeLine: t.printedTypeLine ?? card.typeLine,
    oracleText: t.printedText ?? card.oracleText,
    imageUrl: ownImage ? t.imageUrl : card.imageUrl,
    artist: ownImage ? t.artist : card.artist,
    faces: card.faces.map((face) => {
      const tf = t.faces.find((f) => f.index === face.index);
      return {
        ...face,
        name: tf?.printedName ?? face.name,
        typeLine: tf?.printedTypeLine ?? face.typeLine,
        oracleText: tf?.printedText ?? face.oracleText,
        imageUrl: (ownImage ? tf?.imageUrl : null) ?? face.imageUrl,
      };
    }),
  };
}

/** Whether `inLanguage` shows the translated printing's image (a real one, with its artist). */
export function usesTranslatedImage(card: CardDetail, lang: TranslationLang): boolean {
  const t = card.translations[lang];
  return !!t?.artist && (!!t.imageUrl || t.faces.some((f) => f.imageUrl));
}

/** Whether the translation has any rules text, or only names (then the text stays in English). */
export function hasTranslatedText(card: CardDetail, lang: TranslationLang): boolean {
  const t = card.translations[lang];
  return !!t && (!!t.printedText || t.faces.some((f) => f.printedText));
}
