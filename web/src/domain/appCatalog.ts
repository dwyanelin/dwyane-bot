import type { AppTargetEntry, DevicePlatform, ParsedCommand } from './types';

export const APP_CATALOG: AppTargetEntry[] = [
  {
    id: 'line',
    name: 'LINE',
    packageName: 'jp.naver.line.android',
    aliases: ['line', '賴', '頼', 'line訊息'],
    category: '通訊社交',
    iosScheme: 'line://',
    webUrl: 'https://line.me/R/'
  },
  {
    id: 'youtube',
    name: 'YouTube',
    packageName: 'com.google.android.youtube',
    aliases: ['youtube', 'yt', '油管'],
    category: '影音娛樂',
    iosScheme: 'youtube://',
    webUrl: 'https://www.youtube.com',
    searchUrlTemplate: 'https://www.youtube.com/results?search_query={query}'
  },
  {
    id: 'google-maps',
    name: 'Google Maps',
    packageName: 'com.google.android.apps.maps',
    aliases: ['google maps', '地圖', '導航', 'google地圖'],
    category: '交通導航',
    iosScheme: 'comgooglemaps://',
    webUrl: 'https://www.google.com/maps',
    searchUrlTemplate: 'https://www.google.com/maps/search/?api=1&query={query}'
  },
  {
    id: 'spotify',
    name: 'Spotify',
    packageName: 'com.spotify.music',
    aliases: ['spotify', '聲破天'],
    category: '影音娛樂',
    iosScheme: 'spotify://',
    webUrl: 'https://open.spotify.com',
    searchUrlTemplate: 'https://open.spotify.com/search/{query}'
  },
  {
    id: 'instagram',
    name: 'Instagram',
    packageName: 'com.instagram.android',
    aliases: ['instagram', 'ig', '哀居'],
    category: '通訊社交',
    iosScheme: 'instagram://app',
    webUrl: 'https://www.instagram.com'
  },
  {
    id: 'threads',
    name: 'Threads',
    packageName: 'com.instagram.barcelona',
    aliases: ['threads', '脆'],
    category: '通訊社交',
    iosScheme: 'barcelona://',
    webUrl: 'https://www.threads.net'
  },
  {
    id: 'facebook',
    name: 'Facebook',
    packageName: 'com.facebook.katana',
    aliases: ['facebook', 'fb', '臉書'],
    category: '通訊社交',
    iosScheme: 'fb://',
    webUrl: 'https://www.facebook.com'
  },
  {
    id: 'gmail',
    name: 'Gmail',
    packageName: 'com.google.android.gm',
    aliases: ['gmail', '信箱', '電子郵件'],
    category: '工作效率',
    iosScheme: 'googlegmail://',
    webUrl: 'https://mail.google.com'
  },
  {
    id: 'calendar',
    name: 'Google Calendar',
    packageName: 'com.google.android.calendar',
    aliases: ['calendar', '行事曆', '日曆'],
    category: '工作效率',
    iosScheme: 'googlecalendar://',
    webUrl: 'https://calendar.google.com'
  },
  {
    id: 'chatgpt',
    name: 'ChatGPT',
    packageName: 'com.openai.chatgpt',
    aliases: ['chatgpt', 'gpt'],
    category: 'AI 助理',
    iosScheme: 'chatgpt://',
    webUrl: 'https://chatgpt.com',
    searchUrlTemplate: 'https://chatgpt.com/?q={query}'
  },
  {
    id: 'gemini',
    name: 'Google Gemini',
    packageName: 'com.google.android.apps.bard',
    aliases: ['gemini', '雙子星'],
    category: 'AI 助理',
    iosScheme: 'https://gemini.google.com',
    webUrl: 'https://gemini.google.com'
  },
  {
    id: 'shopee',
    name: '蝦皮購物',
    packageName: 'com.shopee.tw',
    aliases: ['蝦皮', '蝦皮購物', 'shopee'],
    category: '生活購物',
    iosScheme: 'shopeeid://',
    webUrl: 'https://shopee.tw',
    searchUrlTemplate: 'https://shopee.tw/search?keyword={query}'
  },
  {
    id: 'uber',
    name: 'Uber',
    packageName: 'com.ubercab',
    aliases: ['uber', '優步', '叫車'],
    category: '交通導航',
    iosScheme: 'uber://',
    webUrl: 'https://m.uber.com'
  },
  {
    id: 'foodpanda',
    name: 'foodpanda',
    packageName: 'com.global.foodpanda.android',
    aliases: ['foodpanda', '熊貓', '外送'],
    category: '生活購物',
    iosScheme: 'foodpanda://',
    webUrl: 'https://www.foodpanda.com.tw'
  },
  {
    id: 'netflix',
    name: 'Netflix',
    packageName: 'com.netflix.mediaclient',
    aliases: ['netflix', '網飛'],
    category: '影音娛樂',
    iosScheme: 'nflx://',
    webUrl: 'https://www.netflix.com'
  }
];

export function findBestAppMatch(query: string): AppTargetEntry | null {
  const cleaned = query.trim().toLowerCase();
  if (!cleaned) return null;

  for (const app of APP_CATALOG) {
    if (
      app.name.toLowerCase() === cleaned ||
      app.aliases.some((a) => a.toLowerCase() === cleaned)
    ) {
      return app;
    }
  }

  let bestApp: AppTargetEntry | null = null;
  let bestLen = 0;

  for (const app of APP_CATALOG) {
    const tokens = [app.name, ...app.aliases].map((t) => t.toLowerCase());
    for (const token of tokens) {
      if (
        token.length >= 2 &&
        (cleaned.includes(token) || token.includes(cleaned)) &&
        token.length > bestLen
      ) {
        bestApp = app;
        bestLen = token.length;
      }
    }
  }

  return bestApp;
}

export function detectDevicePlatform(userAgent: string): DevicePlatform {
  const ua = userAgent.toLowerCase();
  if (ua.includes('android')) return 'android';
  if (/iphone|ipad|ipod/.test(ua)) return 'ios';
  return 'desktop';
}

export function buildExecutionUrl(
  command: ParsedCommand,
  platform: DevicePlatform
): string | null {
  const q = encodeURIComponent(command.query ?? command.cleanedCommand);

  switch (command.actionType) {
    case 'SET_TIMER':
    case 'SET_ALARM':
      return null;

    case 'NAVIGATE': {
      const isNearby =
        (command.query ?? '').includes('附近') || (command.query ?? '').includes('哪裡');
      if (platform === 'ios') {
        return isNearby
          ? `comgooglemaps://?q=${q}`
          : `comgooglemaps://?daddr=${q}&directionsmode=driving`;
      }
      return isNearby
        ? `https://www.google.com/maps/search/?api=1&query=${q}`
        : `https://www.google.com/maps/dir/?api=1&destination=${q}`;
    }

    case 'MEDIA_SEARCH': {
      if (command.targetPackage === 'com.spotify.music') {
        return platform === 'desktop'
          ? `https://open.spotify.com/search/${q}`
          : `spotify:search:${q}`;
      }
      return `https://www.youtube.com/results?search_query=${q}`;
    }

    case 'CALL_PHONE': {
      const digits = (command.recipient ?? '').replace(/[^\d+]/g, '');
      return digits.length >= 3 ? `tel:${digits}` : 'tel:';
    }

    case 'SEND_MESSAGE': {
      if (command.targetPackage === 'jp.naver.line.android') {
        if (command.messageBody) {
          return `https://line.me/R/msg/text/?${encodeURIComponent(command.messageBody)}`;
        }
        return platform === 'desktop' ? 'https://line.me/R/' : 'line://';
      }
      const bodyParam = command.messageBody
        ? `?body=${encodeURIComponent(command.messageBody)}`
        : '';
      return `sms:${bodyParam}`;
    }

    case 'ASK_AI': {
      if (command.targetAppName?.toLowerCase().includes('gemini')) {
        return 'https://gemini.google.com';
      }
      return `https://chatgpt.com/?q=${q}`;
    }

    case 'OPEN_APP': {
      const app =
        APP_CATALOG.find((a) => a.packageName === command.targetPackage) ??
        (command.targetAppName ? findBestAppMatch(command.targetAppName) : null);
      if (app) {
        if (command.query && app.searchUrlTemplate) {
          return app.searchUrlTemplate.replace('{query}', encodeURIComponent(command.query));
        }
        if (platform === 'ios') {
          return app.iosScheme;
        }
        return app.webUrl;
      }
      return `https://www.google.com/search?q=${q}`;
    }

    case 'OPEN_CAMERA':
    case 'SYSTEM_SETTINGS':
    case 'WEB_SEARCH':
    default:
      return `https://www.google.com/search?q=${q}`;
  }
}
