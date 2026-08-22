import { afterEach, describe, expect, it, vi } from "vitest";
import { LiveAlertFanOutDispatcher } from "../src/notifications/LiveAlertFanOutDispatcher.js";
import { TelegramLiveAlertDispatcher } from "../src/notifications/TelegramLiveAlertDispatcher.js";
import type { LiveAlertDispatcher, LiveStartedEvent } from "../src/webhooks/LiveEventReceiver.js";

const event: LiveStartedEvent = {
  eventId: "event-42",
  eventType: "live.started",
  username: "@creator_name",
  title: "Creator broadcast",
  occurredAt: "2026-08-22T12:34:56Z"
};

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("TelegramLiveAlertDispatcher", () => {
  it("sends a concise live alert to the configured chat", async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ ok: true }), { status: 200 }));
    vi.stubGlobal("fetch", fetchMock);
    const dispatcher = new TelegramLiveAlertDispatcher("123:token", "-100123");

    await dispatcher.notifyLiveStarted(event);

    expect(fetchMock).toHaveBeenCalledWith(
      "https://api.telegram.org/bot123%3Atoken/sendMessage",
      expect.objectContaining({ method: "POST" })
    );
    const body = JSON.parse(fetchMock.mock.calls[0][1].body);
    expect(body).toMatchObject({ chat_id: "-100123", disable_web_page_preview: true });
    expect(body.text).toContain("@creator_name");
  });
});

describe("LiveAlertFanOutDispatcher", () => {
  it("keeps a successful channel accepted when another channel fails", async () => {
    const successful: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockResolvedValue(undefined) };
    const failing: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockRejectedValue(new Error("telegram unavailable")) };
    const warn = vi.spyOn(console, "warn").mockImplementation(() => undefined);
    const dispatcher = new LiveAlertFanOutDispatcher([successful, failing]);

    await expect(dispatcher.notifyLiveStarted(event)).resolves.toBeUndefined();
    expect(successful.notifyLiveStarted).toHaveBeenCalledWith(event);
    expect(failing.notifyLiveStarted).toHaveBeenCalledWith(event);
    expect(warn).toHaveBeenCalledOnce();
  });

  it("returns a delivery error when every enabled channel fails", async () => {
    const failing: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockRejectedValue(new Error("delivery failed")) };
    vi.spyOn(console, "warn").mockImplementation(() => undefined);
    const dispatcher = new LiveAlertFanOutDispatcher([failing]);

    await expect(dispatcher.notifyLiveStarted(event)).rejects.toMatchObject({
      code: "LIVE_ALERT_DELIVERY_FAILED"
    });
  });
});
