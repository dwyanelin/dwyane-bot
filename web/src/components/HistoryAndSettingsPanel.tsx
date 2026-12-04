import { useState } from 'react';
import { BookOpen, ExternalLink, KeyRound, RotateCcw, Trash2 } from 'lucide-react';
import type { CommandHistoryEntry, WebAppSettings } from '../domain/types';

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

export function SettingsAndBlueprintPanel({
  settings,
  initialApiKey,
  onUpdateSettings,
  onSaveApiKey
}: SettingsAndBlueprintPanelProps) {
  const [wakeInput, setWakeInput] = useState(settings.wakePhrases.join(', '));
  const [apiKeyInput, setApiKeyInput] = useState(initialApiKey);
  const [savedNotice, setSavedNotice] = useState('');

  const flashSaved = (msg: string) => {
    setSavedNotice(msg);
    window.setTimeout(() => setSavedNotice(''), 2500);
  };

  return (
    <div className="space-y-5">
      {savedNotice && (
        <div className="rounded-2xl border border-emerald-500/40 bg-emerald-950/50 px-4 py-2.5 text-xs font-semibold text-emerald-300">
          {savedNotice}
        </div>
      )}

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
                  flashSaved('已更新自訂喚醒詞！');
                }
              }}
              className="rounded-xl bg-sky-500 px-4 py-2 text-xs font-bold text-slate-950"
            >
              儲存
            </button>
          </div>
        </div>

        <div className="rounded-2xl border border-slate-800 bg-slate-950/60 p-3.5">
          <div className="flex items-center gap-2">
            <KeyRound className="h-4 w-4 text-sky-400" />
            <p className="text-sm font-semibold text-white">
              選配：Gemini AI 模型與金鑰設定
            </p>
          </div>
          <p className="mt-1 text-xs text-slate-400">
            不填金鑰也能 100% 免費使用內建繁中引擎！若填入個人 Google AI Studio API Key，可自由切換模型並開啟複雜口語推理（Android v1.1.0 更可解鎖不中斷 YouTube 的零打斷音訊直解引擎）。
          </p>
          <div className="mt-2.5 flex flex-wrap gap-1.5">
            {[
              { id: 'gemini-3.8-flash', label: 'Gemini 3.8 Flash（推薦極速）' },
              { id: 'gemini-4-hydrogen', label: 'Gemini 4 Hydrogen（最新代理）' },
              { id: 'gemini-4-carbon', label: 'Gemini 4 Carbon（全能旗艦）' },
              { id: 'gemini-4-neon', label: 'Gemini 4 Neon（深度推理）' },
              { id: 'gemini-2.5-flash', label: 'Gemini 2.5 Flash（相容版）' }
            ].map((m) => (
              <button
                key={m.id}
                type="button"
                onClick={() => {
                  onUpdateSettings({ ...settings, geminiModel: m.id });
                  flashSaved(`已切換模型為 ${m.id}`);
                }}
                className={`rounded-lg border px-2.5 py-1 text-[11px] font-medium transition ${
                  settings.geminiModel === m.id
                    ? 'border-sky-400 bg-sky-500/20 text-sky-200'
                    : 'border-slate-700 bg-slate-900 text-slate-400 hover:text-slate-200'
                }`}
              >
                {m.label}
              </button>
            ))}
          </div>
          <div className="mt-2 flex gap-2">
            <input
              type="password"
              value={apiKeyInput}
              onChange={(e) => setApiKeyInput(e.target.value)}
              placeholder="AIzaSy..."
              className="flex-1 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs text-white"
            />
            <button
              type="button"
              onClick={() => {
                onSaveApiKey(apiKeyInput);
                flashSaved('已儲存 Gemini API 金鑰設定！');
              }}
              className="rounded-xl bg-indigo-500 px-4 py-2 text-xs font-bold text-white hover:bg-indigo-400"
            >
              儲存金鑰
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
