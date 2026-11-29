import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { History, Mic, Settings, Sparkles } from 'lucide-react';
import { buildExecutionUrl, detectDevicePlatform } from './domain/appCatalog';
import { parseLocalIntent, requiresSafetyConfirmation } from './domain/localIntentParser';
import type {
  AssistantStatus,
  CommandHistoryEntry,
  ParsedCommand,
  VoiceMacro,
  WebAppSettings
} from './domain/types';
import { evaluateWakeWord } from './domain/wakeWord';
import {
  playTimerCompleteMelody,
  playWakeChime,
  ScreenWakeLockController,
  speakText
} from './services/audioFeedback';
import { resolveIntentWithGemini } from './services/geminiService';
import { storageService } from './services/storageService';
import { DownloadHeroBanner } from './components/DownloadHeroBanner';
import { HistoryPanel, SettingsAndBlueprintPanel } from './components/HistoryAndSettingsPanel';
import { MacrosAndDirectoryPanel } from './components/MacrosAndDirectoryPanel';
import { VoiceCockpitPanel } from './components/VoiceCockpitPanel';

interface BrowserSpeechRecognitionEvent {
  resultIndex: number;
  results: ArrayLike<{
    isFinal: boolean;
    0: { transcript: string };
  }>;
}

interface BrowserSpeechRecognition {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((event: BrowserSpeechRecognitionEvent) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

type SpeechRecognitionConstructor = new () => BrowserSpeechRecognition;

function getSpeechRecognitionCtor(): SpeechRecognitionConstructor | null {
  if (typeof window === 'undefined') return null;
  const win = window as unknown as {
    SpeechRecognition?: SpeechRecognitionConstructor;
    webkitSpeechRecognition?: SpeechRecognitionConstructor;
  };
  return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
}

export function App() {
  const [activeTab, setActiveTab] = useState<'cockpit' | 'macros' | 'history' | 'settings'>(
    'cockpit'
  );
  const [status, setStatus] = useState<AssistantStatus>('IDLE');
  const [isStandby, setIsStandby] = useState(false);
  const [wakeLockActive, setWakeLockActive] = useState(false);
  const [liveTranscript, setLiveTranscript] = useState('');
  const [lastCommand, setLastCommand] = useState<ParsedCommand | null>(null);
  const [lastExecutionUrl, setLastExecutionUrl] = useState<string | null>(null);
  const [settings, setSettings] = useState<WebAppSettings>(() => storageService.loadSettings());
  const [macros, setMacros] = useState<VoiceMacro[]>(() => storageService.loadMacros());
  const [history, setHistory] = useState<CommandHistoryEntry[]>(() => storageService.loadHistory());
  const [pendingSafety, setPendingSafety] = useState<{
    command: ParsedCommand;
    secondsLeft: number;
  } | null>(null);
  const [activeTimer, setActiveTimer] = useState<{
    label: string;
    remainingSeconds: number;
  } | null>(null);

  const platform = useMemo(
    () => detectDevicePlatform(typeof navigator !== 'undefined' ? navigator.userAgent : ''),
    []
  );
  const speechSupported = useMemo(() => getSpeechRecognitionCtor() !== null, []);

  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);
  const standbyRef = useRef(false);
  const singleShotRef = useRef(false);
  const awakeUntilRef = useRef(0);
  const settingsRef = useRef(settings);
  const macrosRef = useRef(macros);
  const wakeLockController = useRef(new ScreenWakeLockController());

  useEffect(() => {
    settingsRef.current = settings;
  }, [settings]);

  useEffect(() => {
    macrosRef.current = macros;
  }, [macros]);

  useEffect(() => {
    if (!activeTimer) return;
    if (activeTimer.remainingSeconds <= 0) {
      playTimerCompleteMelody();
      speakText(`${activeTimer.label} 時間到囉！`, settingsRef.current.ttsEnabled);
      setActiveTimer(null);
      return;
    }
    const id = window.setTimeout(() => {
      setActiveTimer((prev) =>
        prev ? { ...prev, remainingSeconds: prev.remainingSeconds - 1 } : null
      );
    }, 1000);
    return () => window.clearTimeout(id);
  }, [activeTimer]);

  const executeFinalCommand = useCallback(
    (command: ParsedCommand, latencyMs: number, alreadySpoke = false) => {
      setStatus('EXECUTING');
      if (!alreadySpoke) {
        speakText(command.spokenReply, settingsRef.current.ttsEnabled);
      }

      if (command.actionType === 'SET_TIMER' && command.durationSeconds) {
        setActiveTimer({
          label: command.query ?? '語音計時器',
          remainingSeconds: command.durationSeconds
        });
      }

      const targetUrl = buildExecutionUrl(command, platform);
      setLastExecutionUrl(targetUrl);

      if (targetUrl) {
        try {
          if (targetUrl.startsWith('http')) {
            window.open(targetUrl, '_blank', 'noopener,noreferrer');
          } else {
            window.location.assign(targetUrl);
          }
        } catch {
          // Browser popup blocker fallback: user can click lastExecutionUrl button
        }
      }

      const entry: CommandHistoryEntry = {
        id: `hist_${Date.now()}`,
        timestampEpochMs: Date.now(),
        rawTranscript: command.rawTranscript,
        resolvedSummary: command.spokenReply,
        actionType: command.actionType,
        sourceEngine: command.sourceEngine,
        latencyMs,
        executionUrl: targetUrl ?? undefined
      };
      setHistory(storageService.appendHistory(entry));
      setStatus(standbyRef.current ? 'STANDBY_LISTENING' : 'IDLE');
    },
    [platform]
  );

  useEffect(() => {
    if (!pendingSafety) return;
    if (pendingSafety.secondsLeft <= 0) {
      const cmd = pendingSafety.command;
      setPendingSafety(null);
      executeFinalCommand(cmd, 12, true);
      return;
    }
    const timer = window.setTimeout(() => {
      setPendingSafety((prev) => (prev ? { ...prev, secondsLeft: prev.secondsLeft - 1 } : null));
    }, 1000);
    return () => window.clearTimeout(timer);
  }, [pendingSafety, executeFinalCommand]);

  const handleCommandSubmission = useCallback(
    async (rawText: string) => {
      const trimmed = rawText.trim();
      if (!trimmed) return;

      const cancelSet = new Set(['取消', '不要', '停', 'cancel']);
      if (pendingSafety && cancelSet.has(trimmed.toLowerCase())) {
        setPendingSafety(null);
        setLiveTranscript('已取消指令執行');
        speakText('已為你取消執行', settingsRef.current.ttsEnabled);
        setStatus(standbyRef.current ? 'STANDBY_LISTENING' : 'IDLE');
        return;
      }

      const started = performance.now();
      setLiveTranscript(trimmed);
      setStatus('PROCESSING_INTENT');

      const localParsed = parseLocalIntent(trimmed, macrosRef.current);
      const apiKey = storageService.getGeminiKey();

      let resolved = localParsed;
      if (localParsed.confidence < 0.8 && apiKey) {
        const aiResolved = await resolveIntentWithGemini(
          trimmed,
          apiKey,
          settingsRef.current.geminiModel
        );
        if (aiResolved) {
          resolved = aiResolved;
        }
      }

      const latencyMs = Math.max(1, Math.round(performance.now() - started));
      setLastCommand(resolved);

      if (requiresSafetyConfirmation(resolved, settingsRef.current.safetyConfirmationEnabled)) {
        setStatus('AWAITING_CONFIRMATION');
        speakText(resolved.spokenReply, settingsRef.current.ttsEnabled);
        setPendingSafety({ command: resolved, secondsLeft: 3 });
      } else {
        executeFinalCommand(resolved, latencyMs);
      }
    },
    [executeFinalCommand, pendingSafety]
  );

  const stopRecognitionLoop = useCallback(async () => {
    standbyRef.current = false;
    singleShotRef.current = false;
    setIsStandby(false);
    setStatus('IDLE');
    try {
      recognitionRef.current?.stop();
    } catch {
      // Ignore already stopped
    }
    recognitionRef.current = null;
    await wakeLockController.current.release();
    setWakeLockActive(false);
  }, []);

  const startRecognitionLoop = useCallback(
    async (singleShot: boolean) => {
      const Ctor = getSpeechRecognitionCtor();
      if (!Ctor) {
        setLiveTranscript('此瀏覽器不支援 Web Speech API，請使用 Chrome / Safari 或直接下載上方 Android 原生 APK！');
        return;
      }

      try {
        recognitionRef.current?.stop();
      } catch {
        // Ignore
      }

      standbyRef.current = !singleShot;
      singleShotRef.current = singleShot;
      setIsStandby(true);
      setStatus('STANDBY_LISTENING');

      if (!singleShot && settingsRef.current.keepScreenAwake) {
        const locked = await wakeLockController.current.acquire();
        setWakeLockActive(locked);
      }

      const rec = new Ctor();
      rec.lang = 'zh-TW';
      rec.continuous = !singleShot;
      rec.interimResults = true;

      rec.onresult = (event: BrowserSpeechRecognitionEvent) => {
        for (let i = event.resultIndex; i < event.results.length; i++) {
          const item = event.results[i];
          if (!item) continue;
          const text = item[0].transcript.trim();
          if (!text) continue;

          if (!item.isFinal) {
            setLiveTranscript(text);
            continue;
          }

          const now = Date.now();
          const mode = singleShotRef.current
            ? 'PUSH_TO_TALK'
            : now < awakeUntilRef.current
              ? 'ALWAYS_ON'
              : settingsRef.current.listeningMode;

          const wakeEval = evaluateWakeWord(text, mode, settingsRef.current.wakePhrases);
          if (!wakeEval.triggered) continue;

          playWakeChime();
          if (!wakeEval.commandPayload) {
            awakeUntilRef.current = now + 8000;
            setLiveTranscript('我在聽，請說指令…');
            speakText('請說', settingsRef.current.ttsEnabled);
            continue;
          }

          awakeUntilRef.current = 0;
          void handleCommandSubmission(wakeEval.commandPayload);
        }
      };

      rec.onerror = () => {
        if (singleShotRef.current) {
          void stopRecognitionLoop();
        }
      };

      rec.onend = () => {
        if (singleShotRef.current) {
          void stopRecognitionLoop();
          return;
        }
        if (standbyRef.current) {
          window.setTimeout(() => {
            if (standbyRef.current) {
              try {
                rec.start();
              } catch {
                // Ignore rapid restart race
              }
            }
          }, 350);
        }
      };

      recognitionRef.current = rec;
      try {
        rec.start();
      } catch {
        setLiveTranscript('請允許麥克風權限以啟用語音待命');
      }
    },
    [handleCommandSubmission, stopRecognitionLoop]
  );

  return (
    <div className="min-h-screen bg-[#070C18] pb-24 text-slate-100">
      <div className="mx-auto max-w-5xl space-y-6 px-4 pt-5 sm:px-6">
        <DownloadHeroBanner platform={platform} />

        {activeTab === 'cockpit' && (
          <VoiceCockpitPanel
            status={status}
            isStandby={isStandby}
            speechSupported={speechSupported}
            wakeLockActive={wakeLockActive}
            liveTranscript={liveTranscript}
            lastCommand={lastCommand}
            lastExecutionUrl={lastExecutionUrl}
            pendingSafety={pendingSafety}
            activeTimer={activeTimer}
            settings={settings}
            onToggleStandby={() => {
              if (isStandby) {
                void stopRecognitionLoop();
              } else {
                void startRecognitionLoop(false);
              }
            }}
            onSingleShot={() => void startRecognitionLoop(true)}
            onChangeMode={(mode) => {
              const updated = { ...settings, listeningMode: mode };
              setSettings(updated);
              storageService.saveSettings(updated);
            }}
            onSubmitCommand={(cmd) => void handleCommandSubmission(cmd)}
            onConfirmSafety={() => {
              if (!pendingSafety) return;
              const cmd = pendingSafety.command;
              setPendingSafety(null);
              executeFinalCommand(cmd, 10, true);
            }}
            onCancelSafety={() => {
              setPendingSafety(null);
              speakText('已取消', settings.ttsEnabled);
              setStatus(isStandby ? 'STANDBY_LISTENING' : 'IDLE');
            }}
            onDismissTimer={() => setActiveTimer(null)}
          />
        )}

        {activeTab === 'macros' && (
          <MacrosAndDirectoryPanel
            macros={macros}
            onSaveMacros={(updated) => {
              setMacros(updated);
              storageService.saveMacros(updated);
            }}
            onRunCommand={(cmd) => {
              setActiveTab('cockpit');
              void handleCommandSubmission(cmd);
            }}
          />
        )}

        {activeTab === 'history' && (
          <HistoryPanel
            history={history}
            onReplay={(cmd) => {
              setActiveTab('cockpit');
              void handleCommandSubmission(cmd);
            }}
            onClear={() => {
              storageService.clearHistory();
              setHistory([]);
            }}
          />
        )}

        {activeTab === 'settings' && (
          <SettingsAndBlueprintPanel
            settings={settings}
            initialApiKey={storageService.getGeminiKey()}
            onUpdateSettings={(next) => {
              setSettings(next);
              storageService.saveSettings(next);
            }}
            onSaveApiKey={(key) => storageService.setGeminiKey(key)}
          />
        )}
      </div>

      <nav
        aria-label="主導覽列"
        className="fixed inset-x-0 bottom-0 z-30 border-t border-slate-800/90 bg-[#090F1E]/95 backdrop-blur-lg"
      >
        <div className="mx-auto grid max-w-lg grid-cols-4 px-2 py-2">
          <button
            type="button"
            onClick={() => setActiveTab('cockpit')}
            className={`flex flex-col items-center gap-1 rounded-xl py-1.5 text-xs font-semibold transition ${
              activeTab === 'cockpit' ? 'text-sky-400' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <Mic className="h-5 w-5" />
            <span>待命中心</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('macros')}
            className={`flex flex-col items-center gap-1 rounded-xl py-1.5 text-xs font-semibold transition ${
              activeTab === 'macros' ? 'text-sky-400' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <Sparkles className="h-5 w-5" />
            <span>語音捷徑</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('history')}
            className={`flex flex-col items-center gap-1 rounded-xl py-1.5 text-xs font-semibold transition ${
              activeTab === 'history' ? 'text-sky-400' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <History className="h-5 w-5" />
            <span>執行紀錄</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('settings')}
            className={`flex flex-col items-center gap-1 rounded-xl py-1.5 text-xs font-semibold transition ${
              activeTab === 'settings' ? 'text-sky-400' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <Settings className="h-5 w-5" />
            <span>設定與藍圖</span>
          </button>
        </div>
      </nav>
    </div>
  );
}
