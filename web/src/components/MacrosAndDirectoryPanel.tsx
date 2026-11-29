import { useState } from 'react';
import { Play, Plus, Search, Trash2 } from 'lucide-react';
import { APP_CATALOG } from '../domain/appCatalog';
import type { VoiceMacro } from '../domain/types';

interface MacrosAndDirectoryPanelProps {
  macros: VoiceMacro[];
  onSaveMacros: (updated: VoiceMacro[]) => void;
  onRunCommand: (commandText: string) => void;
}

export function MacrosAndDirectoryPanel({
  macros,
  onSaveMacros,
  onRunCommand
}: MacrosAndDirectoryPanelProps) {
  const [triggerInput, setTriggerInput] = useState('');
  const [targetInput, setTargetInput] = useState('');
  const [appFilter, setAppFilter] = useState('');

  const handleAddMacro = (e: React.FormEvent) => {
    e.preventDefault();
    if (!triggerInput.trim() || !targetInput.trim()) return;
    const nextMacro: VoiceMacro = {
      id: `macro_${Date.now()}`,
      triggerPhrase: triggerInput.trim(),
      targetCommand: targetInput.trim(),
      description: '自訂個人語音捷徑',
      enabled: true
    };
    onSaveMacros([nextMacro, ...macros]);
    setTriggerInput('');
    setTargetInput('');
  };

  const filteredApps = APP_CATALOG.filter((app) => {
    const q = appFilter.trim().toLowerCase();
    if (!q) return true;
    return (
      app.name.toLowerCase().includes(q) ||
      app.category.toLowerCase().includes(q) ||
      app.aliases.some((a) => a.toLowerCase().includes(q))
    );
  });

  return (
    <div className="space-y-6">
      <section className="rounded-3xl border border-slate-800 bg-slate-900/75 p-5">
        <h2 className="text-base font-bold text-white">個人語音暗號捷徑（一句話觸發常用動作）</h2>
        <p className="mt-1 text-xs text-slate-400">
          把每天重複的操作濃縮成專屬暗號，例如說出「回家模式」自動導航回家。
        </p>

        <form onSubmit={handleAddMacro} className="mt-4 grid gap-2.5 sm:grid-cols-5">
          <input
            type="text"
            value={triggerInput}
            onChange={(e) => setTriggerInput(e.target.value)}
            placeholder="當我說出…（例：回家模式）"
            className="rounded-xl border border-slate-800 bg-slate-950 px-3.5 py-2.5 text-xs text-white placeholder-slate-500 sm:col-span-2"
          />
          <input
            type="text"
            value={targetInput}
            onChange={(e) => setTargetInput(e.target.value)}
            placeholder="自動執行…（例：導航去信義區）"
            className="rounded-xl border border-slate-800 bg-slate-950 px-3.5 py-2.5 text-xs text-white placeholder-slate-500 sm:col-span-2"
          />
          <button
            type="submit"
            className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-sky-500 px-4 py-2.5 text-xs font-bold text-slate-950 hover:bg-sky-400"
          >
            <Plus className="h-4 w-4" /> 新增捷徑
          </button>
        </form>

        <div className="mt-4 space-y-2.5">
          {macros.map((macro) => (
            <div
              key={macro.id}
              className="flex items-center justify-between gap-3 rounded-2xl border border-slate-800 bg-slate-950/70 p-3.5"
            >
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2">
                  <span className="font-bold text-white">「{macro.triggerPhrase}」</span>
                  {!macro.enabled && (
                    <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px] text-slate-400">
                      已暫停
                    </span>
                  )}
                </div>
                <p className="truncate text-xs text-sky-400">➔ {macro.targetCommand}</p>
              </div>

              <div className="flex items-center gap-2">
                <input
                  type="checkbox"
                  aria-label={`啟用 ${macro.triggerPhrase}`}
                  checked={macro.enabled}
                  onChange={(e) =>
                    onSaveMacros(
                      macros.map((m) =>
                        m.id === macro.id ? { ...m, enabled: e.target.checked } : m
                      )
                    )
                  }
                  className="h-4 w-4 accent-sky-400"
                />
                <button
                  type="button"
                  aria-label={`執行 ${macro.triggerPhrase}`}
                  onClick={() => onRunCommand(macro.triggerPhrase)}
                  className="rounded-lg bg-slate-800 p-2 text-sky-300 hover:bg-slate-700"
                >
                  <Play className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  aria-label={`刪除 ${macro.triggerPhrase}`}
                  onClick={() => onSaveMacros(macros.filter((m) => m.id !== macro.id))}
                  className="rounded-lg bg-slate-800 p-2 text-rose-400 hover:bg-slate-700"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-3xl border border-slate-800 bg-slate-900/75 p-5">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-base font-bold text-white">
              內建台灣常用 App 深層直達目錄（{APP_CATALOG.length} 款，Android 版更支援全機掃描）
            </h2>
            <p className="text-xs text-slate-400">
              支援繁中口語別名（例如喊「開賴」開 LINE、「開哀居」開 Instagram、「開脆」開 Threads）
            </p>
          </div>
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-500" />
            <input
              type="text"
              value={appFilter}
              onChange={(e) => setAppFilter(e.target.value)}
              placeholder="搜尋 App 或口語別名…"
              className="rounded-xl border border-slate-800 bg-slate-950 py-2 pl-9 pr-3 text-xs text-white placeholder-slate-500"
            />
          </div>
        </div>

        <div className="mt-4 grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
          {filteredApps.map((app) => (
            <div
              key={app.id}
              className="flex items-center justify-between rounded-2xl border border-slate-800 bg-slate-950/60 p-3"
            >
              <div className="min-w-0">
                <p className="text-sm font-semibold text-white">{app.name}</p>
                <p className="truncate text-[11px] text-slate-400">
                  別名：{app.aliases.join(' / ')}
                </p>
              </div>
              <button
                type="button"
                onClick={() => onRunCommand(`打開 ${app.name}`)}
                className="shrink-0 rounded-xl border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs font-medium text-sky-300 hover:border-sky-400/50"
              >
                開啟
              </button>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
