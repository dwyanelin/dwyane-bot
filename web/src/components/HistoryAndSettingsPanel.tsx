import { useState } from 'react';
import {
  BookOpen,
  ExternalLink,
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  RotateCcw,
  ShieldCheck,
  Trash2,
  X
} from 'lucide-react';
import type { CommandHistoryEntry, WebAppSettings } from '../domain/types';
import { maskApiKey, validateGeminiApiKey } from '../services/geminiService';

interface HistoryPanelProps {
  history: CommandHistoryEntry[];
  onReplay: (transcript: string) => void;
  onClear: () => void;
}

export function HistoryPanel({ history, onReplay, onClear }: HistoryPanelProps) {
  return (
    <section className="rounded-3xl border border-slate-800 bg-slate-900/75 p-5">
      <div className="flex items-center justify-between">
        <h2 className="text-base font-bold text-white">指令執行紀錄（{history.length}）</h2>
        {history.length > 0 && (
          <button
            type="button"
            onClick={onClear}
            className="inline-flex items-center gap-1 rounded-xl border border-slate-700 px-3 py-1.5 text-xs text-slate-300 hover:text-rose-300"
          >
            <Trash2 className="h-3.5 w-3.5" /> 清除紀錄
          </button>
        )}
      </div>

      {history.length === 0 ? (
        <p className="mt-4 text-sm text-slate-400">
          目前尚無紀錄。回到「待命中心」講一句話或點選範例晶片即可體驗！
        </p>
      ) : (
        <div className="mt-4 space-y-2.5">
          {history.map((item) => (
            <div
              key={item.id}
              className="flex items-center justify-between gap-3 rounded-2xl border border-slate-800 bg-slate-950/70 p-3.5"
            >
              <div className="min-w-0 flex-1 space-y-0.5">
                <p className="font-semibold text-white">{item.rawTranscript}</p>
                <p className="text-xs text-sky-300">{item.resolvedSummary}</p>
                <p className="text-[11px] text-slate-500">
                  {new Date(item.timestampEpochMs).toLocaleString('zh-TW')} · {item.sourceEngine} ·{' '}
                  {item.latencyMs}ms
                </p>
              </div>
              <div className="flex items-center gap-2">
                {item.executionUrl && (
                  <a
                    href={item.executionUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    aria-label="開啟連結"
                    className="rounded-lg bg-slate-800 p-2 text-slate-300 hover:text-white"
                  >
                    <ExternalLink className="h-4 w-4" />
                  </a>
                )}
                <button
                  type="button"
                  aria-label={`重播 ${item.rawTranscript}`}
                  onClick={() => onReplay(item.rawTranscript)}
                  className="rounded-lg bg-slate-800 p-2 text-sky-400 hover:bg-slate-700"
                >
                  <RotateCcw className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

interface SettingsAndBlueprintPanelProps {
  settings: WebAppSettings;
  initialApiKey: string;
  onUpdateSettings: (next: WebAppSettings) => void;
  onSaveApiKey: (key: string) => void;
}

const SUPPORTED_MODELS = [
  { id: 'gemini-transcribe-1', label: 'Gemini Transcribe 1（官方推薦主力語音 1.0s）' },
  { id: 'gemini-3.5-transcribe', label: 'Gemini 3.5 Transcribe（官方上一代語音備援 1.0s）' },
  { id: 'gemini-3.5-flash-lite', label: 'Gemini 3.5 Flash-Lite（輕量通用模型）' },
  { id: 'gemini-4-hydrogen', label: 'Gemini 4 Hydrogen（最新代理）' },
  { id: 'gemini-4-neon', label: 'Gemini 4 Neon（深度推理）' }
] as const;

export function SettingsAndBlueprintPanel({
  settings,
  initialApiKey,
  onUpdateSettings,
  onSaveApiKey
}: SettingsAndBlueprintPanelProps) {
  const [wakeInput, setWakeInput] = useState(settings.wakePhrases.join(', '));
  const [appliedKey, setAppliedKey] = useState(initialApiKey);
  const [apiKeyDraft, setApiKeyDraft] = useState('');
  const [showKeyText, setShowKeyText] = useState(false);
  const [isValidatingKey, setIsValidatingKey] = useState(false);
  const [keyError, setKeyError] = useState<string | null>(null);
  const [toast, setToast] = useState<{ text: string; tone: 'success' | 'neutral' } | null>(null);

  const showToast = (text: string, tone: 'success' | 'neutral' = 'success') => {
    setToast({ text, tone });
    window.setTimeout(() => setToast(null), 3200);
  };

  const handleApplyKey = async () => {
    const candidate = apiKeyDraft.trim();
    if (!candidate || isValidatingKey) return;
    setIsValidatingKey(true);
    setKeyError(null);
    const result = await validateGeminiApiKey(candidate);
    setIsValidatingKey(false);
    if (result.isValid) {
      onSaveApiKey(candidate);
      setAppliedKey(candidate);
      setApiKeyDraft('');
      showToast(result.message, 'success');
    } else {
      setKeyError(result.message);
    }
  };

  const handleRemoveKey = () => {
    onSaveApiKey('');
    setAppliedKey('');
    setApiKeyDraft('');
    setKeyError(null);
    showToast('已移除 API 金鑰並取消套用，恢復免費本地引擎', 'neutral');
  };

  return (
    <div className="space-y-5">
      {toast && (
        <div
          role="status"
          aria-live="polite"
          className={`fixed bottom-20 left-1/2 z-50 w-[90%] max-w-md -translate-x-1/2 rounded-2xl border px-4 py-3 text-xs font-semibold shadow-2xl backdrop-blur-md ${
            toast.tone === 'success'
              ? 'border-emerald-400/50 bg-emerald-950/90 text-emerald-200'
              : 'border-slate-600 bg-slate-900/95 text-slate-200'
          }`}
        >
          {toast.text}
        </div>
      )}

      <section className="space-y-3 rounded-3xl border border-slate-800 bg-slate-900/75 p-5">
        <div className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-sky-400" />
          <h2 className="text-base font-bold text-white">Gemini AI 金鑰與模型設定</h2>
        </div>
        <p className="text-xs text-slate-400">
          不填金鑰也能 100% 免費使用內建繁中引擎；驗證並套用 Google AI Studio 金鑰後，即可切換最新模型並於 Android 解鎖「零打斷音訊直解引擎」。
        </p>

        {appliedKey ? (
          <div className="flex items-center justify-between gap-3 rounded-2xl border border-emerald-400/40 bg-emerald-950/40 p-3.5">
            <div className="flex min-w-0 items-center gap-3">
              <ShieldCheck className="h-6 w-6 shrink-0 text-emerald-400" />
              <div className="min-w-0">
                <div className="flex items-center gap-2">
                  <p className="text-sm font-bold text-emerald-100">Gemini API 金鑰已套用</p>
                  <span className="rounded-full bg-emerald-500/20 px-2 py-0.5 text-[10px] font-semibold text-emerald-300">
                    已驗證
                  </span>
                </div>
                <p className="mt-0.5 truncate font-mono text-xs text-emerald-300">
                  {maskApiKey(appliedKey)}
                </p>
                <p className="text-[11px] text-emerald-400/80">唯讀鎖定 · 僅存於你的裝置本機</p>
              </div>
            </div>
            <button
              type="button"
              aria-label="移除並取消套用 API 金鑰"
              onClick={handleRemoveKey}
              className="rounded-xl p-2 text-emerald-200 transition hover:bg-emerald-900/60 hover:text-white"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        ) : (
          <div className="space-y-2">
            <div className="relative flex gap-2">
              <input
                type={showKeyText ? 'text' : 'password'}
                value={apiKeyDraft}
                disabled={isValidatingKey}
                onChange={(e) => {
                  setApiKeyDraft(e.target.value);
                  setKeyError(null);
                }}
                placeholder="貼上 Gemini API Key（AIzaSy... 或 AQ....）"
                className={`flex-1 rounded-xl border bg-slate-950 py-2.5 pl-3 pr-10 text-xs text-white focus:outline-none ${
                  keyError
                    ? 'border-rose-500 focus:border-rose-400'
                    : 'border-slate-800 focus:border-sky-400'
                }`}
              />
              <button
                type="button"
                aria-label={showKeyText ? '隱藏金鑰' : '顯示金鑰'}
                onClick={() => setShowKeyText((prev) => !prev)}
                className="absolute right-2.5 top-2.5 text-slate-400 hover:text-slate-200"
              >
                {showKeyText ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            {keyError && <p className="text-xs text-rose-400">{keyError}</p>}
            <button
              type="button"
              disabled={!apiKeyDraft.trim() || isValidatingKey}
              onClick={() => void handleApplyKey()}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-sky-500 px-4 py-2.5 text-xs font-bold text-slate-950 transition hover:bg-sky-400 disabled:opacity-50"
            >
              {isValidatingKey ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>正在向 Google 驗證金鑰…</span>
                </>
              ) : (
                <span>驗證並套用金鑰</span>
              )}
            </button>
          </div>
        )}

        <div className="pt-1">
          <p className="text-xs font-medium text-sky-300">選擇偏好模型（高負載將自動備援切換）：</p>
          <div className="mt-2 flex flex-wrap gap-1.5">
            {SUPPORTED_MODELS.map((m) => (
              <button
                key={m.id}
                type="button"
                onClick={() => {
                  onUpdateSettings({ ...settings, geminiModel: m.id });
                  showToast(`已切換模型為 ${m.id}`, 'success');
                }}
                className={`rounded-lg border px-2.5 py-1.5 text-[11px] font-medium transition ${
                  settings.geminiModel === m.id
                    ? 'border-sky-400 bg-sky-500/20 text-sky-200'
                    : 'border-slate-700 bg-slate-950 text-slate-400 hover:text-slate-200'
                }`}
              >
                {m.label}
              </button>
            ))}
          </div>
        </div>
      </section>

      <section className="space-y-3 rounded-3xl border border-slate-800 bg-slate-900/75 p-5">
        <h2 className="text-base font-bold text-white">偏好與防誤觸設定</h2>

        <label className="flex items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
          <div>
            <p className="text-sm font-semibold text-white">語音播報回饋 (TTS)</p>
            <p className="text-xs text-slate-400">雙手忙碌不看螢幕時，用自然中文語音回報執行動作</p>
          </div>
          <input
            type="checkbox"
            checked={settings.ttsEnabled}
            onChange={(e) => onUpdateSettings({ ...settings, ttsEnabled: e.target.checked })}
            className="h-5 w-5 accent-sky-400"
          />
        </label>

        <label className="flex items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
          <div>
            <p className="text-sm font-semibold text-white">3 秒防誤觸安全確認鎖</p>
            <p className="text-xs text-slate-400">
              撥打電話或傳送訊息前自動倒數 3 秒，防止電視聲或旁人交談誤觸
            </p>
          </div>
          <input
            type="checkbox"
            checked={settings.safetyConfirmationEnabled}
            onChange={(e) =>
              onUpdateSettings({ ...settings, safetyConfirmationEnabled: e.target.checked })
            }
            className="h-5 w-5 accent-sky-400"
          />
        </label>

        <label className="flex items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
          <div>
            <p className="text-sm font-semibold text-white">待命時保持螢幕常亮免鎖屏 (Wake Lock)</p>
            <p className="text-xs text-slate-400">
              手機放在桌面支架或車用支架待命時防止進入指紋鎖定狀態
            </p>
          </div>
          <input
            type="checkbox"
            checked={settings.keepScreenAwake}
            onChange={(e) => onUpdateSettings({ ...settings, keepScreenAwake: e.target.checked })}
            className="h-5 w-5 accent-sky-400"
          />
        </label>

        <div className="rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
          <p className="text-sm font-semibold text-white">自訂語音喚醒詞（以逗號分隔）</p>
          <div className="mt-2 flex gap-2">
            <input
              type="text"
              value={wakeInput}
              onChange={(e) => setWakeInput(e.target.value)}
              className="flex-1 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs text-white"
            />
            <button
              type="button"
              onClick={() => {
                const parsed = wakeInput
                  .split(/[,，]/)
                  .map((s) => s.trim())
                  .filter(Boolean);
                if (parsed.length > 0) {
                  onUpdateSettings({ ...settings, wakePhrases: parsed });
                  showToast('已更新自訂喚醒詞！', 'success');
                }
              }}
              className="rounded-xl bg-sky-500 px-4 py-2 text-xs font-bold text-slate-950"
            >
              儲存
            </button>
          </div>
        </div>
      </section>

      <section className="rounded-3xl border border-sky-500/20 bg-slate-900/75 p-5">
        <div className="flex items-center gap-2 text-sky-300">
          <BookOpen className="h-4 w-4" />
          <h2 className="text-base font-bold">技術共同創辦人白話架構筆記 (AGENTS.md 摘要)</h2>
        </div>
        <div className="mt-3 grid gap-3 text-xs leading-relaxed text-slate-300 sm:grid-cols-2">
          <div className="rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
            <p className="font-bold text-white">為什麼我們同時提供 APK 與 PWA？</p>
            <p className="mt-1 text-slate-400">
              你的 Android 手機安裝原生 APK 後，能享有系統級前景麥克風待命、下拉快捷磚與全機 App 自動開啟；而 PWA 版讓你及未來拿 iPhone 的朋友圈不用透過商店審核，點開網址就能安裝體驗。
            </p>
          </div>
          <div className="rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
            <p className="font-bold text-white">V2 分享給朋友圈時的升級藍圖</p>
            <p className="mt-1 text-slate-400">
              等你個人日常實測穩定後，V2 可加入「一鍵分享捷徑包連結」、「親友免填金鑰雲端 AI 額度」與「跨 App 連續動作巨集（如一句話同時開導航＋播音樂＋報平安）」。
            </p>
          </div>
        </div>
      </section>
    </div>
  );
}
