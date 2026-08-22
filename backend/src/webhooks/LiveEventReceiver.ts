import { createHmac, timingSafeEqual } from "node:crypto";
import { z } from "zod";
import { AppError } from "../utils/errors.js";
import { normalizeUsername } from "../utils/username.js";

const liveStartedEventSchema = z.object({
  eventId: z.string().trim().min(1).max(160),
  eventType: z.literal("live.started"),
  username: z.string().trim().min(1).max(64),
  title: z.string().trim().max(200).optional(),
  occurredAt: z.string().datetime({ offset: true })
}).passthrough();

export type LiveStartedEvent = z.infer<typeof liveStartedEventSchema> & {
  username: string;
};

export interface LiveAlertDispatcher {
  notifyLiveStarted(event: LiveStartedEvent): Promise<void>;
}

export interface LiveEventReceiverConfig {
  enabled: boolean;
  signingSecret?: string;
  deduplicationWindowMs?: number;
}

export class LiveEventReceiver {
  private readonly processedEvents = new Map<string, number>();
  private readonly deduplicationWindowMs: number;

  constructor(
    private readonly config: LiveEventReceiverConfig,
    private readonly dispatcher: LiveAlertDispatcher
  ) {
    this.deduplicationWindowMs = config.deduplicationWindowMs ?? 24 * 60 * 60 * 1000;
  }

  async receive(rawBody: Buffer, providedSignature: string | undefined): Promise<{ duplicate: boolean; username: string }> {
    if (!this.config.enabled) {
      throw new AppError(503, "LIVE_WEBHOOK_DISABLED", "Live event webhooks are not enabled.");
    }
    if (!this.config.signingSecret) {
      throw new AppError(503, "LIVE_WEBHOOK_SECRET_MISSING", "Live event webhook signing is not configured.");
    }
    if (!providedSignature || !this.isValidSignature(rawBody, providedSignature)) {
      throw new AppError(401, "INVALID_WEBHOOK_SIGNATURE", "The live event signature could not be verified.");
    }

    let parsedBody: unknown;
    try {
      parsedBody = JSON.parse(rawBody.toString("utf8"));
    } catch {
      throw new AppError(400, "INVALID_EVENT_BODY", "The live event body must be valid JSON.");
    }

    const parsed = liveStartedEventSchema.safeParse(parsedBody);
    if (!parsed.success) {
      throw new AppError(400, "INVALID_LIVE_EVENT", "The live event does not match the configured provider contract.");
    }

    const event: LiveStartedEvent = {
      ...parsed.data,
      username: normalizeUsername(parsed.data.username)
    };
    this.removeExpiredEvents();

    if (this.processedEvents.has(event.eventId)) {
      return { duplicate: true, username: event.username };
    }

    await this.dispatcher.notifyLiveStarted(event);
    this.processedEvents.set(event.eventId, Date.now() + this.deduplicationWindowMs);
    return { duplicate: false, username: event.username };
  }

  private isValidSignature(rawBody: Buffer, providedSignature: string): boolean {
    const received = providedSignature.replace(/^sha256=/i, "").trim();
    const expected = createHmac("sha256", this.config.signingSecret!).update(rawBody).digest("hex");
    const receivedBytes = Buffer.from(received, "hex");
    const expectedBytes = Buffer.from(expected, "hex");
    return receivedBytes.length === expectedBytes.length && timingSafeEqual(receivedBytes, expectedBytes);
  }

  private removeExpiredEvents(): void {
    const now = Date.now();
    for (const [eventId, expiresAt] of this.processedEvents) {
      if (expiresAt <= now) this.processedEvents.delete(eventId);
    }
  }
}
