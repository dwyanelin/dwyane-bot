import { useEffect, useState } from 'react';
import QRCode from 'qrcode';
import {
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Download,
  QrCode,
  ShieldCheck,
  Smartphone,
  Sparkles
} from 'lucide-react';
import type { DevicePlatform } from '../domain/types';

export const APK_DOWNLOAD_URL =
  'https://github.com/dwyanelin/dwyane-bot/releases/latest/download/dwyane-bot.apk';
export const LIVE_PWA_URL = 'https://dwyanelin.github.io/dwyane-bot/';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

interface DownloadHeroBannerProps {
  platform: DevicePlatform;
}

export function DownloadHeroBanner({ platform }: DownloadHeroBannerProps) {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [showGuide, setShowGuide] = useState(false);
  const [showQrModal, setShowQrModal] = useState(false);
  const [qrSvg, setQrSvg] = useState<string>('');

  useEffect(() => {
    const handler = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  useEffect(() => {
    void QRCode.toString(LIVE_PWA_URL, {
      type: 'svg',
      margin: 1,
      color: { dark: '#38BDF8', light: '#0B1324' }
    }).then(setQrSvg);
  }, []);

  const handleInstallPwa = async () => {
    if (deferredPrompt) {
      await deferredPrompt.prompt();
      setDeferredPrompt(null);
    } else {
      setShowGuide(true);
    }
  };

  return (
    <section className="rounded-3xl border border-sky-500/25 bg-gradient-to-br from-slate-900/95 via-[#0E1A32]/95 to-indigo-950/60 p-5 shadow-2xl shadow-sky-950/30 sm:p-6">
      <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
        <div className="space-y-2.5">
          <div className="inline-flex items-center gap-2 rounded-full border border-sky-400/30 bg-sky-500/10 px-3 py-1 text-xs font-semibold text-sky-300">
            <Sparkles className="h-3.5 w-3.5" />
            <span>Google 工程標準雙軌交付 · v2.0.0 Notion 直寫 ＋ RVX ＋ 本機控制大改版</span>
          </div>
          <h1 className="text-2xl font-extrabold tracking-tight text-white sm:text-3xl">
            Dwyane Bot 隨身語音指令座艙
          </h1>
          <p className="max-w-2xl text-sm leading-relaxed text-slate-300">
            放下「拿起手機 ➔ 指紋解鎖 ➔ 找 App ➔ 打字操作」的繁瑣循環。隨時待命聽懂你的口語指令，直接啟動導航、計時、搜尋影音與開啟全機 App。
          </p>
          <div className="flex flex-wrap items-center gap-3 pt-1 text-xs text-slate-400">
            <span className="inline-flex items-center gap-1 text-emerald-400">
              <ShieldCheck className="h-4 w-4" /> 100% 本機隱私零上傳
            </span>
            <span className="inline-flex items-center gap-1 text-sky-300">
              <CheckCircle2 className="h-4 w-4" /> 免填金鑰開箱即用 · 支援 Gemini Transcribe 1 語音直解
            </span>
          </div>
        </div>

        <div className="flex flex-col gap-2.5 sm:flex-row lg:flex-col xl:flex-row">
          <a
            href={APK_DOWNLOAD_URL}
            className="inline-flex items-center justify-center gap-2.5 rounded-2xl bg-gradient-to-r from-sky-400 to-indigo-500 px-5 py-3.5 text-sm font-bold text-slate-950 shadow-lg shadow-sky-500/25 transition hover:brightness-110 active:scale-[0.99]"
          >
            <Download className="h-4 w-4 stroke-[2.5]" />
            <span>下載 Android 旗艦版 APK</span>
          </a>

          <button
            type="button"
            onClick={() => void handleInstallPwa()}
            className="inline-flex items-center justify-center gap-2 rounded-2xl border border-slate-700 bg-slate-800/80 px-4 py-3.5 text-sm font-semibold text-slate-100 transition hover:border-sky-400/50 hover:bg-slate-800"
          >
            <Smartphone className="h-4 w-4 text-sky-400" />
            <span>
              {platform === 'ios' ? '安裝至 iPhone 主畫面' : '安裝跨平台 PWA 版'}
            </span>
          </button>

          {platform === 'desktop' && (
            <button
              type="button"
              onClick={() => setShowQrModal((prev) => !prev)}
              className="inline-flex items-center justify-center gap-2 rounded-2xl border border-slate-700 bg-slate-900/80 px-4 py-3.5 text-sm font-medium text-slate-200 transition hover:border-sky-400/50"
            >
              <QrCode className="h-4 w-4 text-sky-400" />
              <span>手機掃碼下載</span>
            </button>
          )}
        </div>
      </div>

      {showQrModal && qrSvg && (
        <div className="mt-5 flex flex-col items-center gap-4 rounded-2xl border border-sky-500/20 bg-[#0B1324] p-4 sm:flex-row">
          <div
            className="h-32 w-32 shrink-0 overflow-hidden rounded-xl border border-sky-500/30 p-2"
            dangerouslySetInnerHTML={{ __html: qrSvg }}
          />
          <div className="space-y-1 text-center sm:text-left">
            <p className="text-sm font-bold text-sky-300">打開手機相機掃描 QR Code</p>
            <p className="text-xs leading-relaxed text-slate-300">
              Android 手機掃描後可一鍵下載簽章版原生 APK（具備背景前景語音待命、下拉快捷磚與全機 App 自動開啟）；iPhone 掃描後可透過 Safari「分享 ➔ 加入主畫面」安裝為獨立全螢幕語音座艙。
            </p>
          </div>
        </div>
      )}

      <div className="mt-4 border-t border-slate-800/80 pt-3">
        <button
          type="button"
          onClick={() => setShowGuide((prev) => !prev)}
          className="inline-flex items-center gap-1.5 text-xs font-medium text-sky-400 hover:text-sky-300"
        >
          <span>手機安裝與「免按指紋解鎖」30 秒設定秘訣</span>
          {showGuide ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
        </button>

        {showGuide && (
          <div className="mt-3 grid gap-3 text-xs text-slate-300 sm:grid-cols-3">
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-3.5">
              <p className="font-bold text-sky-300">1. Android 原生 APK 安裝</p>
              <p className="mt-1 leading-relaxed text-slate-400">
                點擊上方「下載 Android 旗艦版 APK」，下載完成後點選開啟；若系統提示「允許來自此來源的應用程式」，開啟允許即可完成安裝。
              </p>
            </div>
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-3.5">
              <p className="font-bold text-emerald-300">2. 免指紋解鎖黃金搭配</p>
              <p className="mt-1 leading-relaxed text-slate-400">
                前往手機「設定 ➔ 安全性與隱私權 ➔ 延伸解鎖 (Smart Lock)」，將你的住家地點或隨身藍牙耳機/手錶加入信任清單，從此在家免按指紋，開口即執行！
              </p>
            </div>
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-3.5">
              <p className="font-bold text-indigo-300">3. iPhone / 網頁版常亮座艙</p>
              <p className="mt-1 leading-relaxed text-slate-400">
                iPhone 請用 Safari 點選底部「分享」圖示 ➔「加入主畫面」。開啟待命時會自動啟動螢幕常亮鎖（Wake Lock），放桌上或車架不會自動鎖屏！
              </p>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
