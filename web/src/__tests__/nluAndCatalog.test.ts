import { describe, expect, it, beforeEach, vi } from 'vitest';
import {
  buildExecutionUrl,
  detectDevicePlatform,
  findBestAppMatch
} from '../domain/appCatalog';
import {
  extractClockTime,
  extractDurationSeconds,
  parseChineseOrArabicInt
} from '../domain/chineseNumbers';
import { parseLocalIntent, requiresSafetyConfirmation } from '../domain/localIntentParser';
import { evaluateWakeWord } from '../domain/wakeWord';
import { ScreenWakeLockController, speakText } from '../services/audioFeedback';
import { parseGeminiApiResponse, resolveIntentWithGemini } from '../services/geminiService';
import { storageService } from '../services/storageService';

describe('WakeWord & ChineseNumber Engines', () => {
  it('triggers on Hey Dwyane and strips punctuation cleanly', () => {
    const res = evaluateWakeWord('嘿 Dwyane，幫我導航去台北 101', 'WAKE_WORD');
    expect(res.triggered).toBe(true);
    expect(res.commandPayload).toBe('幫我導航去台北 101');
  });

  it('ignores ambient chatter in WAKE_WORD mode', () => {
    const res = evaluateWakeWord('今天天氣真不錯', 'WAKE_WORD');
    expect(res.triggered).toBe(false);
  });

  it('parses Mandarin spoken numbers, durations, and clock times', () => {
    expect(parseChineseOrArabicInt('二十五')).toBe(25);
    expect(parseChineseOrArabicInt('一百零五')).toBe(105);
    expect(extractDurationSeconds('倒數十分鐘')).toBe(600);
    expect(extractDurationSeconds('半小時')).toBe(1800);
    expect(extractDurationSeconds('設定一個半小時')).toBe(5400);
    expect(extractClockTime('設早上七點半鬧鐘')).toEqual({ hour24: 7, minute: 30 });
    expect(extractClockTime('下午三點十五分鬧鐘')).toEqual({ hour24: 15, minute: 15 });
    expect(extractClockTime('晚上 09:05 鬧鐘')).toEqual({ hour24: 21, minute: 5 });
  });

  it('handles ALWAYS_ON and empty wake inputs cleanly', () => {
    expect(evaluateWakeWord('', 'WAKE_WORD').triggered).toBe(false);
    const always = evaluateWakeWord('打開 LINE', 'ALWAYS_ON');
    expect(always.triggered).toBe(true);
    expect(always.commandPayload).toBe('打開 LINE');
  });
});

describe('Additional Intents & Services Coverage', () => {
  it('covers media search, alarm, AI query, nearby search, and web fallback URLs', () => {
    const yt = parseLocalIntent('在 YouTube 搜尋台灣美食');
    expect(yt.actionType).toBe('MEDIA_SEARCH');
    expect(buildExecutionUrl(yt, 'desktop')).toContain('youtube.com/results');

    const sp = parseLocalIntent('在 Spotify 播放周杰倫');
    expect(sp.actionType).toBe('MEDIA_SEARCH');
    expect(buildExecutionUrl(sp, 'ios')).toContain('spotify:search:');

    const genericSong = parseLocalIntent('放一首晴天的歌');
    expect(genericSong.actionType).toBe('MEDIA_SEARCH');

    const alarm = parseLocalIntent('設明天早上八點的鬧鐘');
    expect(alarm.actionType).toBe('SET_ALARM');
    expect(buildExecutionUrl(alarm, 'android')).toBeNull();

    const ai = parseLocalIntent('問 ChatGPT 怎麼學好英文');
    expect(ai.actionType).toBe('ASK_AI');
    expect(buildExecutionUrl(ai, 'desktop')).toContain('chatgpt.com');

    const geminiAi = parseLocalIntent('問 Gemini 台北週末活動');
    expect(buildExecutionUrl(geminiAi, 'desktop')).toBe('https://gemini.google.com');

    const nearby = parseLocalIntent('附近哪裡有加油站');
    expect(buildExecutionUrl(nearby, 'ios')).toContain('comgooglemaps://?q=');

    const directApp = parseLocalIntent('LINE');
    expect(directApp.actionType).toBe('OPEN_APP');
    expect(buildExecutionUrl(directApp, 'ios')).toBe('line://');

    const search = parseLocalIntent('查一下高鐵時刻表');
    expect(search.actionType).toBe('WEB_SEARCH');
    expect(buildExecutionUrl(search, 'desktop')).toContain('google.com/search');
  });

  it('handles resolveIntentWithGemini HTTP round-trip and WakeLock gracefully', async () => {
    expect(await resolveIntentWithGemini('測試', '')).toBeNull();

    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      json: async () => ({
        candidates: [
          {
            content: {
              parts: [
                {
                  text: '{"actionType":"NAVIGATE","query":"桃園機場","spokenReply":"導航往桃園機場","riskLevel":"SAFE"}'
                }
              ]
            }
          }
        ]
      })
    } as Response);

    const res = await resolveIntentWithGemini('我要去搭飛機', 'AIzaFakeKey');
    expect(res?.actionType).toBe('NAVIGATE');
    expect(res?.query).toBe('桃園機場');

    speakText('測試語音', false);
    const lock = new ScreenWakeLockController();
    expect(await lock.acquire()).toBe(false);
    await lock.release();
  });
});

describe('LocalIntentParser, AppCatalog & Safety Gate', () => {
  it('maps Taiwanese colloquial aliases accurately', () => {
    expect(findBestAppMatch('賴')?.packageName).toBe('jp.naver.line.android');
    expect(findBestAppMatch('哀居')?.packageName).toBe('com.instagram.android');
    expect(findBestAppMatch('脆')?.packageName).toBe('com.instagram.barcelona');
    expect(findBestAppMatch('熊貓')?.packageName).toBe('com.global.foodpanda.android');
  });

  it('parses navigation, media, timer, and app search commands', () => {
    const nav = parseLocalIntent('導航去日月潭');
    expect(nav.actionType).toBe('NAVIGATE');
    expect(buildExecutionUrl(nav, 'ios')).toContain('comgooglemaps://');
    expect(buildExecutionUrl(nav, 'android')).toContain('google.com/maps/dir');

    const shopee = parseLocalIntent('打開蝦皮搜尋機械鍵盤');
    expect(shopee.actionType).toBe('OPEN_APP');
    expect(shopee.query).toBe('機械鍵盤');
    expect(buildExecutionUrl(shopee, 'desktop')).toContain('shopee.tw/search');
  });

  it('requires safety confirmation for phone calls and messaging', () => {
    const callCmd = parseLocalIntent('打電話給爸爸');
    expect(callCmd.actionType).toBe('CALL_PHONE');
    expect(requiresSafetyConfirmation(callCmd, true)).toBe(true);
    expect(requiresSafetyConfirmation(callCmd, false)).toBe(false);

    const lineMsg = parseLocalIntent('傳LINE給老婆說晚點見');
    expect(lineMsg.actionType).toBe('SEND_MESSAGE');
    expect(lineMsg.messageBody).toBe('晚點見');
    expect(requiresSafetyConfirmation(lineMsg, true)).toBe(true);
  });

  it('detects device platforms from userAgent strings', () => {
    expect(detectDevicePlatform('Mozilla/5.0 (Linux; Android 15; Pixel 9)')).toBe('android');
    expect(detectDevicePlatform('Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X)')).toBe(
      'ios'
    );
    expect(detectDevicePlatform('Mozilla/5.0 (Macintosh; Intel Mac OS X 14_7)')).toBe('desktop');
  });

  it('parses Gemini structured JSON responses and strips code fences', () => {
    const parsed = parseGeminiApiResponse(
      {
        candidates: [
          {
            content: {
              parts: [
                {
                  text: '```json\n{"actionType":"MEDIA_SEARCH","targetAppName":"Spotify","query":"Jazz","spokenReply":"正在播放爵士樂","riskLevel":"SAFE"}\n```'
                }
              ]
            }
          }
        ]
      },
      '放點輕鬆的爵士樂'
    );
    expect(parsed?.actionType).toBe('MEDIA_SEARCH');
    expect(parsed?.sourceEngine).toBe('GEMINI_AI');
    expect(parsed?.targetPackage).toBe('com.spotify.music');
  });
});

describe('Storage Service Persistence', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('persists settings, macros, history, and API key cleanly', () => {
    const defaults = storageService.loadSettings();
    expect(defaults.listeningMode).toBe('WAKE_WORD');

    storageService.saveSettings({ ...defaults, listeningMode: 'ALWAYS_ON' });
    expect(storageService.loadSettings().listeningMode).toBe('ALWAYS_ON');

    storageService.setGeminiKey('  AIzaTestKey123  ');
    expect(storageService.getGeminiKey()).toBe('AIzaTestKey123');

    const history = storageService.appendHistory({
      id: 'h1',
      timestampEpochMs: 1000,
      rawTranscript: '打開 LINE',
      resolvedSummary: '正在開啟 LINE',
      actionType: 'OPEN_APP',
      sourceEngine: 'LOCAL_NLU',
      latencyMs: 3
    });
    expect(history).toHaveLength(1);
    storageService.clearHistory();
    expect(storageService.loadHistory()).toHaveLength(0);
  });
});
