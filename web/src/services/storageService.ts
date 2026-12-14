import type { CommandHistoryEntry, VoiceMacro, WebAppSettings } from '../domain/types';

const KEYS = {
  SETTINGS: 'dwyane_web_settings_v1',
  MACROS: 'dwyane_web_macros_v1',
  HISTORY: 'dwyane_web_history_v1',
  GEMINI_KEY: 'dwyane_web_gemini_key_v1'
} as const;

export const DEFAULT_SETTINGS: WebAppSettings = {
  wakePhrases: ['嘿 dwyane', 'hey dwyane', '嘿小助手', '呼叫小助手'],
  listeningMode: 'WAKE_WORD',
  ttsEnabled: true,
  safetyConfirmationEnabled: true,
  keepScreenAwake: true,
  geminiModel: 'gemini-3.5-flash-lite'
};

export const DEFAULT_MACROS: VoiceMacro[] = [
  {
    id: 'macro_commute',
    triggerPhrase: '下班模式',
    targetCommand: '導航去台北車站',
    description: '一鍵開啟 Google Maps 導航回家或車站',
    enabled: true
  },
  {
    id: 'macro_focus',
    triggerPhrase: '專注模式',
    targetCommand: '在 YouTube 搜尋 Lo-Fi 專注工作音樂',
    description: '開啟無干擾工作音樂清單',
    enabled: true
  },
  {
    id: 'macro_ramen',
    triggerPhrase: '泡麵計時',
    targetCommand: '設定 3 分鐘計時器',
    description: '立即啟動 3 分鐘倒數計時器與鈴聲提醒',
    enabled: true
  },
  {
    id: 'macro_morning',
    triggerPhrase: '早安新聞',
    targetCommand: '在 YouTube 搜尋 今日台灣重點新聞直播',
    description: '早晨免手觸開啟即時新聞直播',
    enabled: true
  }
];

export const storageService = {
  loadSettings(): WebAppSettings {
    try {
      const raw = localStorage.getItem(KEYS.SETTINGS);
      if (!raw) return DEFAULT_SETTINGS;
      return { ...DEFAULT_SETTINGS, ...(JSON.parse(raw) as Partial<WebAppSettings>) };
    } catch {
      return DEFAULT_SETTINGS;
    }
  },

  saveSettings(settings: WebAppSettings): void {
    localStorage.setItem(KEYS.SETTINGS, JSON.stringify(settings));
  },

  loadMacros(): VoiceMacro[] {
    try {
      const raw = localStorage.getItem(KEYS.MACROS);
      if (!raw) return DEFAULT_MACROS;
      return JSON.parse(raw) as VoiceMacro[];
    } catch {
      return DEFAULT_MACROS;
    }
  },

  saveMacros(macros: VoiceMacro[]): void {
    localStorage.setItem(KEYS.MACROS, JSON.stringify(macros));
  },

  loadHistory(): CommandHistoryEntry[] {
    try {
      const raw = localStorage.getItem(KEYS.HISTORY);
      if (!raw) return [];
      return JSON.parse(raw) as CommandHistoryEntry[];
    } catch {
      return [];
    }
  },

  appendHistory(entry: CommandHistoryEntry): CommandHistoryEntry[] {
    const updated = [entry, ...this.loadHistory()].slice(0, 50);
    localStorage.setItem(KEYS.HISTORY, JSON.stringify(updated));
    return updated;
  },

  clearHistory(): void {
    localStorage.removeItem(KEYS.HISTORY);
  },

  getGeminiKey(): string {
    return localStorage.getItem(KEYS.GEMINI_KEY)?.trim() ?? '';
  },

  setGeminiKey(key: string): void {
    const trimmed = key.trim();
    if (trimmed) {
      localStorage.setItem(KEYS.GEMINI_KEY, trimmed);
    } else {
      localStorage.removeItem(KEYS.GEMINI_KEY);
    }
  }
};
