import type { Account, LiveStatus } from "../models/live.js";
import type { LiveProvider } from "../providers/LiveProvider.js";
import { TimedCache } from "../utils/cache.js";
import { normalizeUsername } from "../utils/username.js";

export class LiveStatusService {
  private readonly accountCache: TimedCache<Account>;
  private readonly liveCache: TimedCache<LiveStatus>;

  constructor(private readonly provider: LiveProvider, ttlSeconds: number) {
    const ttlMs = Math.max(5, ttlSeconds) * 1_000;
    this.accountCache = new TimedCache<Account>(ttlMs);
    this.liveCache = new TimedCache<LiveStatus>(ttlMs);
  }

  async getAccount(input: string): Promise<Account> {
    const username = normalizeUsername(input);
    return this.accountCache.get(username) ?? await this.fetchAccount(username);
  }

  async getLiveStatus(input: string): Promise<LiveStatus> {
    const username = normalizeUsername(input);
    return this.liveCache.get(username) ?? await this.fetchLiveStatus(username);
  }

  private async fetchAccount(username: string): Promise<Account> {
    const account = await this.provider.getAccount(username);
    this.accountCache.set(username, account);
    return account;
  }

  private async fetchLiveStatus(username: string): Promise<LiveStatus> {
    const status = await this.provider.getLiveStatus(username);
    // Any provider returning a non-https URL is prevented from exposing it to Android clients.
    if (status.playback.url && !status.playback.url.startsWith("https://")) {
      status.playback = { available: false, reason: "Playback source rejected by security policy." };
    }
    status.source = this.provider.name;
    if (this.provider.name === "tiktools") {
      status.sourceDisclosure = "TikTools is an independent third-party LIVE data provider. This is not an official TikTok integration and availability depends on the provider plan and connection quota.";
    }
    this.liveCache.set(username, status);
    return status;
  }
}
