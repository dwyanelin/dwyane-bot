export type ListeningMode = 'WAKE_WORD' | 'ALWAYS_ON' | 'PUSH_TO_TALK';

export type AssistantStatus =
  | 'IDLE'
  | 'STANDBY_LISTENING'
  | 'WAKE_TRIGGERED'
  | 'PROCESSING_INTENT'
  | 'AWAITING_CONFIRMATION'
  | 'EXECUTING'
  | 'ERROR';

export type CommandActionType =
  | 'NAVIGATE'
  | 'MEDIA_SEARCH'
  | 'SET_TIMER'
  | 'SET_ALARM'
  | 'OPEN_APP'
  | 'SEND_MESSAGE'
  | 'CALL_PHONE'
  | 'WEB_SEARCH'
  | 'ASK_AI'
  | 'OPEN_CAMERA'
  | 'SYSTEM_SETTINGS';

export type SafetyRiskLevel = 'SAFE' | 'CONFIRM_REQUIRED';

export type DevicePlatform = 'android' | 'ios' | 'desktop';

export interface AppTargetEntry {
  id: string;
  name: string;
  packageName: string;
  aliases: string[];
  category: string;
  iosScheme: string;
  webUrl: string;
  searchUrlTemplate?: string;
}

export interface ParsedCommand {
  actionType: CommandActionType;
  rawTranscript: string;
  cleanedCommand: string;
  targetAppName?: string;
  targetPackage?: string;
  query?: string;
  recipient?: string;
  messageBody?: string;
  hour?: number;
  minute?: number;
  durationSeconds?: number;
  spokenReply: string;
  confidence: number;
  riskLevel: SafetyRiskLevel;
  sourceEngine: 'MACRO' | 'LOCAL_NLU' | 'GEMINI_AI';
}

export interface VoiceMacro {
  id: string;
  triggerPhrase: string;
  targetCommand: string;
  description: string;
  enabled: boolean;
}

export interface CommandHistoryEntry {
  id: string;
  timestampEpochMs: number;
  rawTranscript: string;
  resolvedSummary: string;
  actionType: CommandActionType;
  sourceEngine: string;
  latencyMs: number;
  executionUrl?: string;
}

export interface WebAppSettings {
  wakePhrases: string[];
  listeningMode: ListeningMode;
  ttsEnabled: boolean;
  safetyConfirmationEnabled: boolean;
  keepScreenAwake: boolean;
  geminiModel: string;
}
