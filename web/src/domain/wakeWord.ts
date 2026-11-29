import type { ListeningMode } from './types';

export interface WakeDetectionResult {
  triggered: boolean;
  commandPayload: string;
  matchedWakePhrase?: string;
}

const DEFAULT_PHONETIC_ALIASES = [
  '嘿 dwyane',
  '嘿dwyane',
  'hey dwyane',
  'heydwyane',
  '嘿 dwayne',
  'hey dwayne',
  '黑 dwyane',
  '嘿德韋恩',
  '嘿小助手',
  '呼叫小助手',
  '小助手',
  '嘿小幫手'
];

export function evaluateWakeWord(
  transcript: string,
  mode: ListeningMode,
  customWakePhrases: string[] = []
): WakeDetectionResult {
  const trimmed = transcript.trim();
  if (!trimmed) {
    return { triggered: false, commandPayload: '' };
  }

  const stripped = stripWakePrefix(trimmed, customWakePhrases);

  if (mode === 'ALWAYS_ON' || mode === 'PUSH_TO_TALK') {
    return {
      triggered: stripped.command.trim().length > 0,
      commandPayload: stripped.command,
      matchedWakePhrase: stripped.matchedWake
    };
  }

  if (stripped.matchedWake) {
    return {
      triggered: true,
      commandPayload: stripped.command,
      matchedWakePhrase: stripped.matchedWake
    };
  }

  return { triggered: false, commandPayload: '' };
}

function stripWakePrefix(
  input: string,
  customWakePhrases: string[]
): { command: string; matchedWake?: string } {
  const seen = new Set<string>();
  const candidates = [...customWakePhrases, ...DEFAULT_PHONETIC_ALIASES]
    .map((p) => p.trim())
    .filter((p) => {
      const key = p.toLowerCase().replace(/\s+/g, '');
      if (!key || seen.has(key)) return false;
      seen.add(key);
      return true;
    })
    .sort((a, b) => b.length - a.length);

  const lowerInput = input.toLowerCase();

  for (const phrase of candidates) {
    const compactTarget = phrase.toLowerCase().replace(/\s+/g, '');
    const prefixLen = computePrefixLengthIgnoringSpaces(lowerInput, compactTarget);
    if (prefixLen > 0) {
      const remainder = input
        .slice(prefixLen)
        .replace(/^[\s,，。！!、:：]+/, '')
        .trim();
      return { command: remainder, matchedWake: phrase };
    }
  }

  return { command: input };
}

function computePrefixLengthIgnoringSpaces(source: string, compactTarget: string): number {
  let targetIdx = 0;
  let sourceIdx = 0;
  while (sourceIdx < source.length && targetIdx < compactTarget.length) {
    const ch = source[sourceIdx];
    if (ch === ' ') {
      sourceIdx++;
      continue;
    }
    if (ch !== compactTarget[targetIdx]) {
      return -1;
    }
    sourceIdx++;
    targetIdx++;
  }
  return targetIdx === compactTarget.length ? sourceIdx : -1;
}
