import { findBestAppMatch } from './appCatalog';
import { extractClockTime, extractDurationSeconds } from './chineseNumbers';
import type { ParsedCommand, VoiceMacro } from './types';

const POLITE_PREFIXES = [
  '請幫我',
  '麻煩幫我',
  '可以幫我',
  '幫我',
  '請',
  '麻煩',
  '我要',
  '我想',
  '現在'
];

export function parseLocalIntent(
  rawTranscript: string,
  macros: VoiceMacro[] = []
): ParsedCommand {
  const original = rawTranscript.trim();
  const matchedMacro = matchVoiceMacro(original, macros);
  const workingText = matchedMacro ? matchedMacro.targetCommand : stripPolitePrefix(original);
  const engine: ParsedCommand['sourceEngine'] = matchedMacro ? 'MACRO' : 'LOCAL_NLU';

  const timer = parseTimer(original, workingText, engine);
  if (timer) return timer;

  const alarm = parseAlarm(original, workingText, engine);
  if (alarm) return alarm;

  const nav = parseNavigation(original, workingText, engine);
  if (nav) return nav;

  const call = parseCall(original, workingText, engine);
  if (call) return call;

  const message = parseMessage(original, workingText, engine);
  if (message) return message;

  const media = parseMedia(original, workingText, engine);
  if (media) return media;

  const askAi = parseAskAi(original, workingText, engine);
  if (askAi) return askAi;

  const openApp = parseOpenApp(original, workingText, engine);
  if (openApp) return openApp;

  return {
    actionType: 'WEB_SEARCH',
    rawTranscript: original,
    cleanedCommand: workingText,
    query: workingText,
    spokenReply: `正在為你搜尋：${workingText}`,
    confidence: 0.55,
    riskLevel: 'SAFE',
    sourceEngine: engine
  };
}

export function requiresSafetyConfirmation(
  command: ParsedCommand,
  safetyGateEnabled: boolean
): boolean {
  if (!safetyGateEnabled) return false;
  if (command.riskLevel === 'CONFIRM_REQUIRED') return true;
  return command.actionType === 'CALL_PHONE' || command.actionType === 'SEND_MESSAGE';
}

function matchVoiceMacro(input: string, macros: VoiceMacro[]): VoiceMacro | undefined {
  const normalized = input.toLowerCase().replace(/\s+/g, '');
  return macros.find(
    (m) =>
      m.enabled &&
      m.triggerPhrase.trim().length > 0 &&
      m.triggerPhrase.trim().toLowerCase().replace(/\s+/g, '') === normalized
  );
}

function stripPolitePrefix(input: string): string {
  const trimmed = input.trim();
  for (const prefix of POLITE_PREFIXES) {
    if (trimmed.startsWith(prefix) && trimmed.length > prefix.length) {
      return trimmed.slice(prefix.length).trim();
    }
  }
  return trimmed;
}

function parseTimer(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  if (!text.includes('計時') && !text.includes('倒數') && !text.toLowerCase().includes('timer')) {
    return null;
  }
  const seconds = extractDurationSeconds(text);
  if (!seconds) return null;

  const display = seconds % 60 === 0 ? `${seconds / 60} 分鐘` : `${seconds} 秒`;
  const label = text
    .replace(/(設定|設一個|設|幫我|倒數|計時器|計時)/g, '')
    .replace(/[0-9零〇一二兩三四五六七八九十]+\s*(個)?(小時|鐘頭|分鐘|分|秒鐘|秒|半)/g, '')
    .trim();

  return {
    actionType: 'SET_TIMER',
    rawTranscript: raw,
    cleanedCommand: text,
    durationSeconds: seconds,
    query: label || 'Dwyane 語音計時',
    spokenReply: `好的，已啟動 ${display} 倒數計時`,
    confidence: 0.96,
    riskLevel: 'SAFE',
    sourceEngine
  };
}

function parseAlarm(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  if (
    !text.includes('鬧鐘') &&
    !text.includes('叫我起床') &&
    !text.toLowerCase().includes('alarm')
  ) {
    return null;
  }
  const clock = extractClockTime(text);
  if (!clock) return null;

  const paddedMin = String(clock.minute).padStart(2, '0');
  const labelMatch = /(?:提醒我|叫我|備註|標籤(?:是|為)?)\s*(.+)$/.exec(text);
  const label = labelMatch?.[1]?.trim() || undefined;
  return {
    actionType: 'SET_ALARM',
    rawTranscript: raw,
    cleanedCommand: text,
    query: label,
    hour: clock.hour24,
    minute: clock.minute,
    spokenReply: label
      ? `好的，已記錄 ${clock.hour24}:${paddedMin} 的鬧鐘：${label}`
      : `好的，已記錄 ${clock.hour24}:${paddedMin} 的鬧鐘提醒`,
    confidence: 0.95,
    riskLevel: 'SAFE',
    sourceEngine
  };
}

function parseNavigation(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const navMatch =
    /^(?:用\s*(?:Google\s*Maps|地圖)\s*)?(?:導航(?:到|去|往)?|帶我去|怎麼去|去|路線到)\s*(.+)$/i.exec(
      text
    );
  if (navMatch?.[1] && !text.includes('打開') && !text.includes('開啟')) {
    const dest = navMatch[1].trim();
    return {
      actionType: 'NAVIGATE',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: 'Google Maps',
      targetPackage: 'com.google.android.apps.maps',
      query: dest,
      spokenReply: `正在開啟 Google 地圖導航前往 ${dest}`,
      confidence: 0.95,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  const nearbyMatch = /^(附近(?:哪裡有|有什麼|的)?\s*.+|.+在哪裡)$/.exec(text);
  if (nearbyMatch?.[1]) {
    const place = nearbyMatch[1].trim();
    return {
      actionType: 'NAVIGATE',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: 'Google Maps',
      targetPackage: 'com.google.android.apps.maps',
      query: place,
      spokenReply: `正在地圖上搜尋：${place}`,
      confidence: 0.9,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  return null;
}

function parseCall(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const match = /^(?:打電話給|撥電話給|打給|撥號給|call)\s*(.+)$/i.exec(text);
  if (!match?.[1]) return null;
  const recipient = match[1].trim();
  return {
    actionType: 'CALL_PHONE',
    rawTranscript: raw,
    cleanedCommand: text,
    recipient,
    spokenReply: `準備撥號給 ${recipient}，請確認`,
    confidence: 0.93,
    riskLevel: 'CONFIRM_REQUIRED',
    sourceEngine
  };
}

function parseMessage(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const match =
    /^(?:(?:打開|開啟|用)\s*(?:LINE|line|賴|頼)\s*)?(?:傳(?:LINE|line|賴|簡訊|訊息)?給|密|發訊息給)\s*([^說:：,，]+?)(?:\s*(?:說|內容是|:|：)\s*(.+))?$/.exec(
      text
    );
  if (!match?.[1]) return null;

  const recipient = match[1].trim();
  const messageBody = match[2]?.trim() || undefined;
  const isSms = text.includes('簡訊');

  return {
    actionType: 'SEND_MESSAGE',
    rawTranscript: raw,
    cleanedCommand: text,
    targetAppName: isSms ? '簡訊' : 'LINE',
    targetPackage: isSms ? undefined : 'jp.naver.line.android',
    recipient,
    messageBody,
    spokenReply: `準備開啟 ${isSms ? '簡訊' : 'LINE'} 傳訊息給 ${recipient}`,
    confidence: 0.92,
    riskLevel: 'CONFIRM_REQUIRED',
    sourceEngine
  };
}

function parseMedia(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const spotifyMatch =
    /^(?:(?:打開|開啟|用|在)\s*(?:Spotify|spotify|聲破天)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$/.exec(
      text
    );
  if (spotifyMatch?.[1]) {
    const query = spotifyMatch[1].trim();
    return {
      actionType: 'MEDIA_SEARCH',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: 'Spotify',
      targetPackage: 'com.spotify.music',
      query,
      spokenReply: `正在 Spotify 搜尋播放：${query}`,
      confidence: 0.95,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  const ytMatch =
    /^(?:(?:打開|開啟|用|在)\s*(?:YouTube|youtube|YT|yt|油管)\s*)(?:播放|放|看|搜尋|找)?\s*(.+)$/.exec(
      text
    );
  if (ytMatch?.[1]) {
    const query = ytMatch[1].trim();
    return {
      actionType: 'MEDIA_SEARCH',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: 'YouTube',
      targetPackage: 'com.google.android.youtube',
      query,
      spokenReply: `正在 YouTube 搜尋：${query}`,
      confidence: 0.95,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  const genericPlay = /^(?:播放|放一首|我想聽|聽)\s*(.+?)(?:的歌|音樂)?$/.exec(text);
  if (genericPlay?.[1] && !text.includes('打開')) {
    const query = genericPlay[1].trim();
    return {
      actionType: 'MEDIA_SEARCH',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: 'YouTube',
      targetPackage: 'com.google.android.youtube',
      query,
      spokenReply: `正在為你播放：${query}`,
      confidence: 0.88,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  return null;
}

function parseAskAi(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const aiMatch = /^(?:問\s*(?:ChatGPT|Gemini|AI)|用\s*(?:ChatGPT|Gemini)\s*(?:查|問)?)\s*(.+)$/i.exec(
    text
  );
  if (!aiMatch?.[1]) return null;
  const query = aiMatch[1].trim();
  const isGemini = text.toLowerCase().includes('gemini');
  return {
    actionType: 'ASK_AI',
    rawTranscript: raw,
    cleanedCommand: text,
    targetAppName: isGemini ? 'Google Gemini' : 'ChatGPT',
    targetPackage: isGemini ? 'com.google.android.apps.bard' : 'com.openai.chatgpt',
    query,
    spokenReply: `正在開啟 ${isGemini ? 'Gemini' : 'ChatGPT'} 詢問：${query}`,
    confidence: 0.93,
    riskLevel: 'SAFE',
    sourceEngine
  };
}

function parseOpenApp(
  raw: string,
  text: string,
  sourceEngine: ParsedCommand['sourceEngine']
): ParsedCommand | null {
  const openMatch = /^(?:打開|開啟|啟動|開|去|用|open)\s*(.+?)(?:\s*(?:搜尋|找|查|買|點)\s*(.+))?$/i.exec(
    text
  );
  if (openMatch?.[1]) {
    const appCandidate = openMatch[1].trim();
    const taskQuery = openMatch[2]?.trim() || undefined;
    const matched = findBestAppMatch(appCandidate);
    if (matched) {
      return {
        actionType: 'OPEN_APP',
        rawTranscript: raw,
        cleanedCommand: text,
        targetAppName: matched.name,
        targetPackage: matched.packageName,
        query: taskQuery,
        spokenReply: taskQuery
          ? `正在開啟 ${matched.name} 並搜尋 ${taskQuery}`
          : `正在開啟 ${matched.name}`,
        confidence: 0.94,
        riskLevel: 'SAFE',
        sourceEngine
      };
    }
  }

  const directApp = text.length <= 12 ? findBestAppMatch(text) : null;
  if (directApp) {
    return {
      actionType: 'OPEN_APP',
      rawTranscript: raw,
      cleanedCommand: text,
      targetAppName: directApp.name,
      targetPackage: directApp.packageName,
      spokenReply: `正在開啟 ${directApp.name}`,
      confidence: 0.86,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  const searchMatch = /^(?:查一下|查詢|搜尋|google|查)\s*(.+)$/i.exec(text);
  if (searchMatch?.[1]) {
    const query = searchMatch[1].trim();
    return {
      actionType: 'WEB_SEARCH',
      rawTranscript: raw,
      cleanedCommand: text,
      query,
      spokenReply: `正在搜尋：${query}`,
      confidence: 0.9,
      riskLevel: 'SAFE',
      sourceEngine
    };
  }

  return null;
}
