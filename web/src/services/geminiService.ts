import { APP_CATALOG, findBestAppMatch } from '../domain/appCatalog';
import type { CommandActionType, ParsedCommand, SafetyRiskLevel } from '../domain/types';

interface GeminiIntentPayload {
  actionType?: string;
  targetAppName?: string | null;
  targetPackage?: string | null;
  query?: string | null;
  recipient?: string | null;
  messageBody?: string | null;
  hour?: number | null;
  minute?: number | null;
  durationSeconds?: number | null;
  spokenReply?: string;
  riskLevel?: string;
}

const VALID_ACTIONS = new Set<CommandActionType>([
  'NAVIGATE',
  'MEDIA_SEARCH',
  'SET_TIMER',
  'SET_ALARM',
  'OPEN_APP',
  'SEND_MESSAGE',
  'CALL_PHONE',
  'WEB_SEARCH',
  'ASK_AI',
  'OPEN_CAMERA',
  'SYSTEM_SETTINGS'
]);

export async function resolveIntentWithGemini(
  transcript: string,
  apiKey: string,
  model = 'gemini-3.5-flash-lite'
): Promise<ParsedCommand | null> {
  if (!apiKey.trim()) return null;

  try {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
      model
    )}:generateContent?key=${encodeURIComponent(apiKey.trim())}`;

    const appSummary = APP_CATALOG.map((a) => `${a.name}(${a.packageName})`).join(', ');
    const prompt = [
      'You are Dwyane Bot voice command intent parser. Return ONLY raw JSON:',
      '{"actionType":"NAVIGATE|MEDIA_SEARCH|SET_TIMER|SET_ALARM|OPEN_APP|SEND_MESSAGE|CALL_PHONE|WEB_SEARCH|ASK_AI|OPEN_CAMERA|SYSTEM_SETTINGS",',
      '"targetAppName":string|null,"targetPackage":string|null,"query":string|null,',
      '"recipient":string|null,"messageBody":string|null,"hour":number|null,"minute":number|null,',
      '"durationSeconds":number|null,"spokenReply":"Traditional Chinese concise reply","riskLevel":"SAFE|CONFIRM_REQUIRED"}',
      `Supported apps: ${appSummary}`,
      `User transcript: ${transcript}`
    ].join('\n');

    const response = await fetch(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        contents: [{ parts: [{ text: prompt }] }],
        generationConfig: {
          temperature: 0.1,
          responseMimeType: 'application/json'
        }
      }),
      signal: AbortSignal.timeout(6000)
    });

    if (!response.ok) return null;
    const rawJson = (await response.json()) as unknown;
    return parseGeminiApiResponse(rawJson, transcript);
  } catch {
    return null;
  }
}

export function parseGeminiApiResponse(
  rawResponse: unknown,
  originalTranscript: string
): ParsedCommand | null {
  try {
    const root = rawResponse as {
      candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
    };
    const candidateText = root.candidates?.[0]?.content?.parts?.[0]?.text;
    if (!candidateText) return null;

    const cleaned = candidateText
      .trim()
      .replace(/^```json\s*/i, '')
      .replace(/^```\s*/, '')
      .replace(/\s*```$/, '')
      .trim();

    const payload = JSON.parse(cleaned) as GeminiIntentPayload;
    const upperAction = (payload.actionType ?? 'WEB_SEARCH').toUpperCase() as CommandActionType;
    const actionType: CommandActionType = VALID_ACTIONS.has(upperAction)
      ? upperAction
      : 'WEB_SEARCH';

    const matchedApp = payload.targetAppName ? findBestAppMatch(payload.targetAppName) : null;
    const riskLevel: SafetyRiskLevel =
      payload.riskLevel?.toUpperCase() === 'CONFIRM_REQUIRED' ||
      actionType === 'CALL_PHONE' ||
      actionType === 'SEND_MESSAGE'
        ? 'CONFIRM_REQUIRED'
        : 'SAFE';

    return {
      actionType,
      rawTranscript: originalTranscript,
      cleanedCommand: originalTranscript,
      targetAppName: payload.targetAppName ?? matchedApp?.name ?? undefined,
      targetPackage: payload.targetPackage ?? matchedApp?.packageName ?? undefined,
      query: payload.query ?? undefined,
      recipient: payload.recipient ?? undefined,
      messageBody: payload.messageBody ?? undefined,
      hour: payload.hour ?? undefined,
      minute: payload.minute ?? undefined,
      durationSeconds: payload.durationSeconds ?? undefined,
      spokenReply: payload.spokenReply ?? '好的，馬上為你執行',
      confidence: 0.95,
      riskLevel,
      sourceEngine: 'GEMINI_AI'
    };
  } catch {
    return null;
  }
}
