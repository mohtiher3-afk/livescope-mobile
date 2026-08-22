import { afterEach, describe, expect, it, vi } from "vitest";
import { TikToolsLiveProvider } from "../src/providers/TikToolsLiveProvider.js";
import { ProviderUnavailableError } from "../src/utils/errors.js";

describe("TikToolsLiveProvider", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("returns a verified offline status when the provider explicitly reports offline", async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({
      status_code: 0,
      data: { unique_id: "creator", room_id: null, alive: false, alive_status: "offline" }
    }), { status: 200 }));
    vi.stubGlobal("fetch", fetchMock);

    const result = await new TikToolsLiveProvider("test-key", "https://api.tik.tools", 2_000).getLiveStatus("@creator");

    expect(result.isLive).toBe(false);
    expect(result.sourceUrl).toBe("https://www.tiktok.com/@creator/live");
    expect(fetchMock).toHaveBeenCalledOnce();
    const [url, options] = fetchMock.mock.calls[0] as [URL, RequestInit];
    expect(url.pathname).toBe("/webcast/room_id");
    expect(url.searchParams.get("apiKey")).toBe("test-key");
    expect(options.body).toBe(JSON.stringify({ unique_id: "creator" }));
  });

  it("returns a verified live status when the provider explicitly reports live", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify({
      status_code: 0,
      data: { unique_id: "creator", room_id: "123", alive: true, alive_status: "live" }
    }), { status: 200 })));

    const result = await new TikToolsLiveProvider("test-key").getLiveStatus("creator");

    expect(result.isLive).toBe(true);
  });

  it("rejects an unknown liveness result instead of treating it as offline", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify({
      status_code: 0,
      data: { unique_id: "creator", room_id: null, alive: null, alive_status: "unknown" }
    }), { status: 200 })));

    await expect(new TikToolsLiveProvider("test-key").getLiveStatus("creator"))
      .rejects.toBeInstanceOf(ProviderUnavailableError);
  });
});
