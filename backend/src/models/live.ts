export type Playback = {
  available: boolean;
  url?: string;
  reason?: string;
};

export type Account = {
  username: string;
  displayName?: string;
  profileImage?: string;
  sourceUrl?: string;
  lastCheckedAt: string;
};

export type LiveStatus = Account & {
  isLive: boolean;
  title?: string;
  viewerCount?: number;
  category?: string;
  startedAt?: string;
  playback: Playback;
};

export type ProviderName = "mock" | "authorized";
