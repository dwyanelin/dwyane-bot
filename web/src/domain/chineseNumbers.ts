const DIGIT_MAP: Record<string, number> = {
  零: 0,
  〇: 0,
  一: 1,
  二: 2,
  兩: 2,
  三: 3,
  四: 4,
  五: 5,
  六: 6,
  七: 7,
  八: 8,
  九: 9
};

export function parseChineseOrArabicInt(raw: string): number | null {
  const cleaned = raw.trim();
  if (!cleaned) return null;
  if (/^\d+$/.test(cleaned)) {
    return Number.parseInt(cleaned, 10);
  }

  let result = 0;
  let temp = 0;
  let hasToken = false;

  for (const ch of cleaned) {
    const mapped = DIGIT_MAP[ch];
    if (mapped !== undefined) {
      temp = mapped;
      hasToken = true;
    } else if (ch === '十') {
      result += (temp === 0 ? 1 : temp) * 10;
      temp = 0;
      hasToken = true;
    } else if (ch === '百') {
      result += (temp === 0 ? 1 : temp) * 100;
      temp = 0;
      hasToken = true;
    }
  }
  result += temp;
  return hasToken ? result : null;
}

export function extractDurationSeconds(text: string): number | null {
  const hourMatch =
    /([0-9零〇一二兩三四五六七八九十]+)\s*(?:個)?\s*(半)?\s*(?:小時|鐘頭)/.exec(text);
  if (!hourMatch && (text.includes('半小時') || text.includes('半個小時'))) {
    return 1800;
  }
  const minMatch = /([0-9零〇一二兩三四五六七八九十]+)\s*分(?:鐘)?/.exec(text);
  const secMatch = /([0-9零〇一二兩三四五六七八九十]+)\s*秒(?:鐘)?/.exec(text);

  const hours = hourMatch?.[1] ? (parseChineseOrArabicInt(hourMatch[1]) ?? 0) : 0;
  const hasHalfHour = hourMatch?.[2] === '半';
  const minutes = minMatch?.[1] ? (parseChineseOrArabicInt(minMatch[1]) ?? 0) : 0;
  const seconds = secMatch?.[1] ? (parseChineseOrArabicInt(secMatch[1]) ?? 0) : 0;

  let total = hours * 3600 + minutes * 60 + seconds;
  if (hasHalfHour && minutes === 0) {
    total += 1800;
  }
  return total > 0 ? total : null;
}

export interface ClockTime {
  hour24: number;
  minute: number;
}

export function extractClockTime(text: string): ClockTime | null {
  const isPm = text.includes('下午') || text.includes('晚上') || text.includes('傍晚');
  const isAm = text.includes('早上') || text.includes('上午') || text.includes('凌晨');

  const colonMatch = /(\d{1,2})\s*[:：]\s*(\d{1,2})/.exec(text);
  if (colonMatch?.[1] && colonMatch[2]) {
    const rawHour = Number.parseInt(colonMatch[1], 10);
    const min = Number.parseInt(colonMatch[2], 10);
    return normalizeClock(rawHour, min, isPm, isAm);
  }

  const spokenMatch =
    /([0-9零〇一二兩三四五六七八九十]+)\s*點(?:\s*(半|([0-9零〇一二兩三四五六七八九十]+)\s*分?))?/.exec(
      text
    );
  if (!spokenMatch?.[1]) return null;

  const rawHour = parseChineseOrArabicInt(spokenMatch[1]);
  if (rawHour === null) return null;

  let minute = 0;
  if (spokenMatch[2] === '半') {
    minute = 30;
  } else if (spokenMatch[3]) {
    minute = parseChineseOrArabicInt(spokenMatch[3]) ?? 0;
  }
  return normalizeClock(rawHour, minute, isPm, isAm);
}

function normalizeClock(
  rawHour: number,
  minute: number,
  isPm: boolean,
  isAm: boolean
): ClockTime | null {
  if (minute < 0 || minute > 59 || rawHour < 0 || rawHour > 24) return null;
  let adjusted = rawHour;
  if (isPm && rawHour >= 1 && rawHour <= 11) {
    adjusted = rawHour + 12;
  } else if ((isAm && rawHour === 12) || rawHour === 24) {
    adjusted = 0;
  }
  return adjusted >= 0 && adjusted <= 23 ? { hour24: adjusted, minute } : null;
}
