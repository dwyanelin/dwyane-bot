import { useState } from 'react';
import {
  AlertTriangle,
  Bolt,
  Clock,
  ExternalLink,
  Mic,
  MicOff,
  Radio,
  Send,
  ShieldAlert,
  Sun
} from 'lucide-react';
import type {
  AssistantStatus,
  ListeningMode,
  ParsedCommand,
  WebAppSettings
} from '../domain/types';

interface PendingSafetyPrompt {
  command: ParsedCommand;
  secondsLeft: number;
}

interface ActiveTimerState {
  label: string;
  remainingSeconds: number;
}

interface VoiceCockpitPanelProps {
  status: AssistantStatus;
  isStandby: boolean;
  speechSupported: boolean;
  wakeLockActive: boolean;
  liveTranscript: string;
  lastCommand: ParsedCommand | null;
  lastExecutionUrl: string | null;
  pendingSafety: PendingSafetyPrompt | null;
  activeTimer: ActiveTimerState | null;
  settings: WebAppSettings;
  onToggleStandby: () => void;
  onSingleShot: () => void;
  onChangeMode: (mode: ListeningMode) => void;
  onSubmitCommand: (text: string) => void;
  onConfirmSafety: () => void;
  onCancelSafety: () => void;
  onDismissTimer: () => void;
}

const SAMPLE_COMMANDS = [
  '導航去台北 101',
  '在 YouTube 搜尋周杰倫晴天',
  '設定 3 分鐘計時器',
  '設明天早上七點半的鬧鐘',
  '打開 LINE',
  '打開蝦皮搜尋無線耳機',
  '在 Spotify 播放爵士樂',
  '問 ChatGPT 怎麼做番茄炒蛋'
];

export function VoiceCockpitPanel({
  status,
  isStandby,
  speechSupported,
  wakeLockActive,
  liveTranscript,
  lastCommand,
  lastExecutionUrl,
  pendingSafety,
  activeTimer,
  settings,
  onToggleStandby,
  onSingleShot,
  onChangeMode,
  onSubmitCommand,
  onConfirmSafety,
  onCancelSafety,
  onDismissTimer
}: VoiceCockpitPanelProps) {
  const [manualText, setManualText] = useState('');

  const handleFormSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!manualText.trim()) return;
    onSubmitCommand(manualText.trim());
    setManualText('');
  };

  return (
    <div className="space-y-5">
      {pendingSafety && (
        <div
          role="alert"
          className="rounded-2xl border border-rose-500/50 bg-rose-950/60 p-4 shadow-lg"
        >
          <div className="flex items-center gap-2 text-rose-300">
            <ShieldAlert className="h-5 w-5 shrink-0" />
            <span className="font-bold">
              防誤觸安全鎖 · {pendingSafety.secondsLeft} 秒後自動執行
            </span>
          </div>
          <p className="mt-1.5 text-sm text-white">{pendingSafety.command.spokenReply}</p>
          <div className="mt-3 flex gap-2.5">
            <button
              type="button"
              onClick={onConfirmSafety}
              className="rounded-xl bg-emerald-500 px-4 py-2 text-xs font-bold text-slate-950 hover:bg-emerald-400"
            >
              立即執行
            </button>
            <button
              type="button"
              onClick={onCancelSafety}
              className="rounded-xl border border-rose-400/40 bg-rose-950 px-4 py-2 text-xs font-semibold text-rose-200 hover:bg-rose-900"
            >
              取消執行（或直接喊「取消」）
            </button>
          </div>
        </div>
      )}

      {activeTimer && (
        <div className="flex items-center justify-between rounded-2xl border border-emerald-500/40 bg-emerald-950/40 px-4 py-3">
          <div className="flex items-center gap-3">
            <Clock className="h-5 w-5 text-emerald-400" />
            <div>
              <p className="text-xs text-emerald-300">{activeTimer.label}</p>
              <p className="font-mono text-xl font-bold text-white">
                {Math.floor(activeTimer.remainingSeconds / 60)
                  .toString()
                  .padStart(2, '0')}
                :
                {(activeTimer.remainingSeconds % 60).toString().padStart(2, '0')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onDismissTimer}
            className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-slate-300 hover:text-white"
          >
            關閉計時
          </button>
        </div>
      )}

      <div className="flex flex-col items-center rounded-3xl border border-slate-800 bg-slate-900/75 p-6 text-center shadow-xl">
        <div className="relative flex h-40 w-40 items-center justify-center">
          <div
            className={`absolute inset-2 rounded-full ${
              isStandby
                ? 'animate-orb-breathe bg-gradient-to-tr from-sky-500/35 via-indigo-500/35 to-emerald-400/35 blur-md'
                : 'bg-slate-800/40'
            }`}
          />
          <button
            type="button"
            aria-label={isStandby ? '停止語音待命' : '啟動語音隨時待命'}
            onClick={onToggleStandby}
            className={`relative z-10 flex h-28 w-28 items-center justify-center rounded-full border-2 shadow-2xl transition active:scale-95 ${
              isStandby
                ? 'border-sky-300/60 bg-gradient-to-br from-sky-400 via-indigo-500 to-sky-600 text-white shadow-sky-500/40'
                : 'border-slate-700 bg-slate-800 text-slate-300 hover:border-sky-400/50 hover:text-white'
            }`}
          >
            {isStandby ? <Radio className="h-11 w-11 animate-pulse" /> : <MicOff className="h-10 w-10" />}
          </button>
        </div>

        <h2 className="mt-3 text-lg font-bold text-white">
          {status === 'EXECUTING'
            ? '正在開啟目標應用程式…'
            : isStandby && settings.listeningMode === 'WAKE_WORD'
              ? '隨時待命中 · 說「嘿 Dwyane」喚醒指令'
              : isStandby
                ? '免喚醒詞極速聆聽中 · 開口即執行'
                : '點擊光球啟動「隨時待命」語音雷達'}
        </h2>

        <div className="mt-2 flex flex-wrap items-center justify-center gap-2 text-xs text-slate-400">
          {wakeLockActive && (
            <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2.5 py-0.5 text-amber-300">
              <Sun className="h-3.5 w-3.5" /> 螢幕常亮免鎖屏已啟用
            </span>
          )}
          {!speechSupported && (
            <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2.5 py-0.5 text-amber-300">
              <AlertTriangle className="h-3.5 w-3.5" /> 目前瀏覽器建議使用 Chrome / Safari 開啟麥克風辨識，或直接使用下方文字測試
            </span>
          )}
        </div>

        <div className="mt-4 flex flex-wrap justify-center gap-2.5">
          <button
            type="button"
            onClick={onToggleStandby}
            className="rounded-xl bg-sky-500 px-4 py-2.5 text-xs font-bold text-slate-950 transition hover:bg-sky-400"
          >
            {isStandby ? '停止背景待命' : '開啟隨時待命'}
          </button>
          <button
            type="button"
            onClick={onSingleShot}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800 px-4 py-2.5 text-xs font-semibold text-slate-200 hover:border-sky-400/50"
          >
            <Mic className="h-3.5 w-3.5 text-sky-400" /> 單次語音收音
          </button>
        </div>

        <div className="mt-4 inline-flex rounded-xl border border-slate-800 bg-slate-950/80 p-1 text-xs">
          <button
            type="button"
            onClick={() => onChangeMode('WAKE_WORD')}
            className={`rounded-lg px-3 py-1.5 font-medium transition ${
              settings.listeningMode === 'WAKE_WORD'
                ? 'bg-sky-500/20 text-sky-300'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            喚醒詞模式（防誤觸）
          </button>
          <button
            type="button"
            onClick={() => onChangeMode('ALWAYS_ON')}
            className={`rounded-lg px-3 py-1.5 font-medium transition ${
              settings.listeningMode === 'ALWAYS_ON'
                ? 'bg-sky-500/20 text-sky-300'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            免喚醒詞直達（極速）
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-800 bg-slate-900/75 p-4">
        <p className="text-xs font-semibold uppercase tracking-wider text-sky-400">
          即時語音與意圖解析狀態
        </p>
        <p className="mt-1.5 text-base font-medium text-slate-100">
          {liveTranscript || '等待語音指令…（試著說：「嘿 Dwyane，導航去台北 101」）'}
        </p>

        {lastCommand && (
          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-800 bg-slate-950/70 p-3">
            <div className="space-y-0.5">
              <div className="flex items-center gap-2 text-xs text-slate-400">
                <span className="rounded bg-sky-500/20 px-1.5 py-0.5 font-mono text-sky-300">
                  {lastCommand.sourceEngine}
                </span>
                <span className="font-mono">{lastCommand.actionType}</span>
              </div>
              <p className="text-sm font-medium text-emerald-300">{lastCommand.spokenReply}</p>
            </div>

            {lastExecutionUrl && (
              <a
                href={lastExecutionUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 rounded-xl bg-sky-500/20 px-3 py-2 text-xs font-semibold text-sky-300 hover:bg-sky-500/30"
              >
                <span>手動開啟目標頁</span>
                <ExternalLink className="h-3.5 w-3.5" />
              </a>
            )}
          </div>
        )}
      </div>

      <form onSubmit={handleFormSubmit} className="flex gap-2">
        <input
          type="text"
          value={manualText}
          onChange={(e) => setManualText(e.target.value)}
          placeholder="文字模擬語音指令（例：打開蝦皮搜尋藍牙耳機、下班模式）"
          className="flex-1 rounded-2xl border border-slate-800 bg-slate-900/90 px-4 py-3 text-sm text-white placeholder-slate-500 focus:border-sky-400 focus:outline-none"
        />
        <button
          type="submit"
          aria-label="送出指令"
          className="inline-flex items-center gap-1.5 rounded-2xl bg-sky-500 px-5 py-3 text-sm font-bold text-slate-950 transition hover:bg-sky-400"
        >
          <Send className="h-4 w-4" />
          <span className="hidden sm:inline">執行</span>
        </button>
      </form>

      <div className="space-y-2">
        <p className="text-xs font-semibold text-slate-400">點選晶片立即實測直達引擎：</p>
        <div className="flex flex-wrap gap-2">
          {SAMPLE_COMMANDS.map((sample) => (
            <button
              key={sample}
              type="button"
              onClick={() => onSubmitCommand(sample)}
              className="inline-flex items-center gap-1.5 rounded-full border border-slate-800 bg-slate-900/80 px-3.5 py-1.5 text-xs text-slate-200 transition hover:border-sky-400/50 hover:bg-slate-800 hover:text-sky-300"
            >
              <Bolt className="h-3 w-3 text-sky-400" />
              <span>{sample}</span>
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
