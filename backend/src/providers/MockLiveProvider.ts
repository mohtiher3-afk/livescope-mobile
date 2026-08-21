import type { Account, LiveStatus } from "../models/live.js";
import { AccountNotFoundError, ProviderUnavailableError } from "../utils/errors.js";
import type { LiveProvider } from "./LiveProvider.js";

const now = () => new Date().toISOString();
const avatar = (username: string) => `https://api.dicebear.com/9.x/initials/svg?seed=${encodeURIComponent(username)}`;

/**
 * Local, explicit development data. It does not access TikTok. The optional HLS URL is an openly
 * published Mux test stream and exists solely to exercise the Media3 player, never as TikTok data.
 */
export class MockLiveProvider implements LiveProvider {
  readonly name = "mock" as const;

  async getAccount(username: string): Promise<Account> {
    if (username === "@missing_user") throw new AccountNotFoundError();
    if (username === "@network_error") throw new ProviderUnavailableError("Mock network failure requested.");
    return {
      username,
      displayName: username === "@offline_creator" ? "Offline Creator" : "Sample Live Creator",
      profileImage: avatar(username),
      sourceUrl: `https://www.tiktok.com/${username}`,
      lastCheckedAt: now()
    };
  }

  async getLiveStatus(username: string): Promise<LiveStatus> {
    const account = await this.getAccount(username);
    if (username === "@offline_creator") {
      return { ...account, isLive: false, playback: { available: false, reason: "Account is currently offline." } };
    }
    if (username === "@playable_demo") {
      return {
        ...account,
        isLive: true,
        title: "Mock HLS playback demonstration",
        viewerCount: 125,
        category: "Development",
        startedAt: new Date(Date.now() - 20 * 60_000).toISOString(),
        playback: { available: true, url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8" }
      };
    }
    return {
      ...account,
      isLive: true,
      title: "Public LIVE detected — mock data",
      viewerCount: 12458,
      category: "Technology",
      startedAt: new Date(Date.now() - 35 * 60_000).toISOString(),
      playback: { available: false, reason: "Authorized playback source unavailable." }
    };
  }
}
