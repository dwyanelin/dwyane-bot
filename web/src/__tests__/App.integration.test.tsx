import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from '../App';
import { APK_DOWNLOAD_URL } from '../components/DownloadHeroBanner';

describe('Dwyane Bot Full App Integration', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.spyOn(window, 'open').mockImplementation(() => null);
  });

  it('renders direct Android APK download button and executes sample command', async () => {
    render(<App />);

    const apkLink = screen.getByRole('link', { name: /下載 Android 旗艦版 APK/i });
    expect(apkLink).toHaveAttribute('href', APK_DOWNLOAD_URL);

    const timerChip = screen.getByRole('button', { name: '設定 3 分鐘計時器' });
    fireEvent.click(timerChip);

    await waitFor(() => {
      expect(screen.getByText(/好的，已啟動 3 分鐘 倒數計時/)).toBeInTheDocument();
    });
    expect(screen.getByText('03:00')).toBeInTheDocument();
  });

  it('intercepts high-risk phone call command with 3-second safety confirmation gate', async () => {
    render(<App />);

    const input = screen.getByPlaceholderText(/文字模擬語音指令/);
    fireEvent.change(input, { target: { value: '打電話給王小明' } });
    fireEvent.submit(input.closest('form')!);

    const alertBanner = await screen.findByRole('alert');
    expect(alertBanner).toHaveTextContent(/防誤觸安全鎖/);
    expect(alertBanner).toHaveTextContent(/準備撥號給 王小明/);

    const cancelBtn = screen.getByRole('button', { name: /取消執行/ });
    fireEvent.click(cancelBtn);

    await waitFor(() => {
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });
  });

  it('navigates across Macros, History, and Settings tabs seamlessly', async () => {
    render(<App />);

    fireEvent.click(screen.getByRole('button', { name: '語音捷徑' }));
    expect(screen.getByText(/個人語音暗號捷徑/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '執行 下班模式' }));
    await waitFor(() => {
      expect(screen.getByText(/正在開啟 Google 地圖導航前往 台北車站/)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: '執行紀錄' }));
    expect(screen.getByText('下班模式')).toBeInTheDocument();
  });

  it('validates and locks Gemini API key into read-only card with one-tap X removal', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200
    } as Response);

    render(<App />);
    fireEvent.click(screen.getByRole('button', { name: '設定與藍圖' }));

    const keyInput = screen.getByPlaceholderText(/貼上 Gemini API Key/);
    fireEvent.change(keyInput, { target: { value: 'AQ.FakeTestKeyForUiVerification9876' } });
    fireEvent.click(screen.getByRole('button', { name: '驗證並套用金鑰' }));

    await waitFor(() => {
      expect(screen.getByText('Gemini API 金鑰已套用')).toBeInTheDocument();
    });
    expect(screen.queryByPlaceholderText(/貼上 Gemini API Key/)).not.toBeInTheDocument();
    expect(screen.getByText('AQ.Fak••••••••9876')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent(/API 金鑰驗證成功/);

    fireEvent.click(screen.getByRole('button', { name: '移除並取消套用 API 金鑰' }));

    await waitFor(() => {
      expect(screen.getByPlaceholderText(/貼上 Gemini API Key/)).toBeInTheDocument();
    });
    expect(screen.getByRole('status')).toHaveTextContent(/已移除 API 金鑰並取消套用/);
  });
});
