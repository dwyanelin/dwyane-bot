export function playWakeChime(): void {
  playToneSequence([
    { freq: 587.33, durationSec: 0.08, delaySec: 0 },
    { freq: 880, durationSec: 0.12, delaySec: 0.09 }
  ]);
}

export function playTimerCompleteMelody(): void {
  playToneSequence([
    { freq: 523.25, durationSec: 0.14, delaySec: 0 },
    { freq: 659.25, durationSec: 0.14, delaySec: 0.16 },
    { freq: 783.99, durationSec: 0.18, delaySec: 0.32 },
    { freq: 1046.5, durationSec: 0.28, delaySec: 0.52 }
  ]);
}

function playToneSequence(
  notes: Array<{ freq: number; durationSec: number; delaySec: number }>
): void {
  try {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const now = ctx.currentTime;

    for (const note of notes) {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(note.freq, now + note.delaySec);
      gain.gain.setValueAtTime(0.12, now + note.delaySec);
      gain.gain.exponentialRampToValueAtTime(0.001, now + note.delaySec + note.durationSec);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now + note.delaySec);
      osc.stop(now + note.delaySec + note.durationSec);
    }
  } catch {
    // Ignore audio context autoplay restrictions gracefully
  }
}

export function speakText(text: string, enabled: boolean): void {
  if (!enabled || !text.trim() || typeof window === 'undefined' || !('speechSynthesis' in window)) {
    return;
  }
  try {
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'zh-TW';
    utterance.rate = 1.08;
    window.speechSynthesis.speak(utterance);
  } catch {
    // Graceful fallback when speech synthesis is unavailable
  }
}

export class ScreenWakeLockController {
  private sentinel: WakeLockSentinel | null = null;

  async acquire(): Promise<boolean> {
    try {
      if ('wakeLock' in navigator && navigator.wakeLock) {
        this.sentinel = await navigator.wakeLock.request('screen');
        return true;
      }
      return false;
    } catch {
      return false;
    }
  }

  async release(): Promise<void> {
    try {
      await this.sentinel?.release();
      this.sentinel = null;
    } catch {
      this.sentinel = null;
    }
  }
}
