import { createHmac } from "node:crypto";
import { describe, expect, it, vi } from "vitest";
import { AppError } from "../src/utils/errors.js";
import { LiveEventReceiver, type LiveAlertDispatcher, type LiveStartedEvent } from "../src/webhooks/LiveEventReceiver.js";

const secret = "test-live-webhook-secret";
const payload = {
  eventId: "event-123",
  eventType: "live.started",
  username: "Creator.Name",
  title: "Friday LIVE",
  occurredAt: "2026-08-22T12:34:56Z"
};

function signedPayload(value = payload): { rawBody: Buffer; signature: string } {
  const rawBody = Buffer.from(JSON.stringify(value));
  const signature = `sha256=${createHmac("sha256", secret).update(rawBody).digest("hex")}`;
  return { rawBody, signature };
}

describe("LiveEventReceiver", () => {
  it("accepts a correctly signed live.started event and normalizes the username", async () => {
    const dispatcher: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockResolvedValue(undefined) };
    const receiver = new LiveEventReceiver({ enabled: true, signingSecret: secret }, dispatcher);
    const { rawBody, signature } = signedPayload();

    await expect(receiver.receive(rawBody, signature)).resolves.toEqual({ duplicate: false, username: "@creator.name" });
    expect(dispatcher.notifyLiveStarted).toHaveBeenCalledWith(expect.objectContaining({ username: "@creator.name" }));
  });

  it("rejects an event with an invalid signature before dispatch", async () => {
    const dispatcher: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockResolvedValue(undefined) };
    const receiver = new LiveEventReceiver({ enabled: true, signingSecret: secret }, dispatcher);
    const { rawBody } = signedPayload();

    await expect(receiver.receive(rawBody, "sha256=not-valid")).rejects.toMatchObject<Partial<AppError>>({
      status: 401,
      code: "INVALID_WEBHOOK_SIGNATURE"
    });
    expect(dispatcher.notifyLiveStarted).not.toHaveBeenCalled();
  });

  it("does not dispatch a duplicate event twice", async () => {
    const dispatcher: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockResolvedValue(undefined) };
    const receiver = new LiveEventReceiver({ enabled: true, signingSecret: secret }, dispatcher);
    const { rawBody, signature } = signedPayload();

    await receiver.receive(rawBody, signature);
    await expect(receiver.receive(rawBody, signature)).resolves.toEqual({ duplicate: true, username: "@creator.name" });
    expect(dispatcher.notifyLiveStarted).toHaveBeenCalledTimes(1);
  });

  it("fails closed when webhook delivery is disabled", async () => {
    const dispatcher: LiveAlertDispatcher = { notifyLiveStarted: vi.fn().mockResolvedValue(undefined) };
    const receiver = new LiveEventReceiver({ enabled: false, signingSecret: secret }, dispatcher);
    const { rawBody, signature } = signedPayload();

    await expect(receiver.receive(rawBody, signature)).rejects.toMatchObject<Partial<AppError>>({
      status: 503,
      code: "LIVE_WEBHOOK_DISABLED"
    });
  });
});
