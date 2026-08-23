import type { Account, LiveStatus } from "../models/live.js";
import { ProviderUnavailableError } from "../utils/errors.js";
import { normalizeUsername } from "../utils/username.js";
import type { LiveProvider } from "./LiveProvider.js";

type TikToolsRoomIdResponse = {
  status_code?: number;
  data?: {
    unique_id?: string;
    room_id?: string | number | null;
    alive?: boolean | null;
    alive_status?: "live" | "offline" | "unknown";
    cached?: boolean;
    stale_fix?: boolean;
  };
};

/**
 * TikTools is an independent third-party provider. Its documented room_id
 * endpoint reports tri-state liveness; unknown and transport failures always
 * remain unavailable rather than becoming a false offline verdict.
 */
export class TikToolsLiveProvider implements LiveProvider {
  readonly name = "tiktools" as const;

  constructor(
    private readonly apiKey: string,
    private readonly apiBaseUrl = process.env.TIKTOOLS_API_BASE_URL || "https://api.tik.tools",
    private readonly timeoutMs = Number(process.env.TIKTOOLS_STATUS_TIMEOUT_MS || 12_000)
  ) {}

  async getAccount(username: string): Promise<Account> {
    const normalized = normalizeUsername(username);
    return {
      username: normalized,
      displayName: normalized,
      sourceUrl: `https://www.tiktok.com/${normalized}`,
      lastCheckedAt: new Date().toISOString()
    };
  }

  async getLiveStatus(username: string): Promise<LiveStatus> {
    const normalized = normalizeUsername(username);
    const liveness = await this.fetchLiveness(normalized.replace(/^@/, ""));
    const checkedAt = new Date().toISOString();
    return {
      username: normalized,
      displayName: normalized,
      sourceUrl: `https://www.tiktok.com/${normalized}/live`,
      lastCheckedAt: checkedAt,
      isLive: liveness.alive,
      playback: {
        available: false,
        reason: "Status supplied by TikTools. Open TikTok's public LIVE page to watch."
      }
    };
  }

  private async fetchLiveness(username: string): Promise<{ alive: boolean }> {
    const endpoint = new URL("/webcast/room_id", this.apiBaseUrl);
    endpoint.searchParams.set("apiKey", this.apiKey);
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), Math.max(2_000, this.timeoutMs));

    try {
      const response = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ unique_id: username }),
        signal: controller.signal
      });
      if (!response.ok) {
        throw new ProviderUnavailableError(`TikTools status request was not accepted (HTTP ${response.status}).`);
      }
      const payload = await response.json() as TikToolsRoomIdResponse;
      const data = payload.data;
      if (!data || data.alive_status === "unknown" || data.alive == null) {
        throw new ProviderUnavailableError("TikTools could not verify the current live status.");
      }
      if (data.alive_status === "live" && data.alive !== true) {
        throw new ProviderUnavailableError("TikTools returned an inconsistent live status.");
      }
      if (data.alive_status === "offline" && data.alive !== false) {
        throw new ProviderUnavailableError("TikTools returned an inconsistent offline status.");
      }
      return { alive: data.alive };
    } catch (error) {
      if (error instanceof ProviderUnavailableError) throw error;
      throw new ProviderUnavailableError("TikTools status check is temporarily unavailable.");
    } finally {
      clearTimeout(timeout);
    }
  }
}

export class DisabledTikToolsLiveProvider implements LiveProvider {
  readonly name = "tiktools" as const;

  async getAccount(_username: string): Promise<Account> {
    throw new ProviderUnavailableError("TikTools is not configured. Set TIKTOOLS_API_KEY in Render before selecting this provider.");
  }

  async getLiveStatus(_username: string): Promise<LiveStatus> {
    throw new ProviderUnavailableError("TikTools is not configured. Set TIKTOOLS_API_KEY in Render before selecting this provider.");
  }
}
