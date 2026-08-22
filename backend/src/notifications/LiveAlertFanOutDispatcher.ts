import { AppError } from "../utils/errors.js";
import type { LiveAlertDispatcher, LiveStartedEvent } from "../webhooks/LiveEventReceiver.js";

export class LiveAlertFanOutDispatcher implements LiveAlertDispatcher {
  constructor(private readonly dispatchers: LiveAlertDispatcher[]) {}

  async notifyLiveStarted(event: LiveStartedEvent): Promise<void> {
    const results = await Promise.allSettled(
      this.dispatchers.map((dispatcher) => dispatcher.notifyLiveStarted(event))
    );
    const succeeded = results.some((result) => result.status === "fulfilled");

    for (const result of results) {
      if (result.status === "rejected") {
        console.warn("Live alert delivery channel failed", {
          eventId: event.eventId,
          username: event.username,
          error: result.reason instanceof Error ? result.reason.message : "unknown"
        });
      }
    }

    if (!succeeded) {
      throw new AppError(503, "LIVE_ALERT_DELIVERY_FAILED", "No enabled live alert channel accepted the event.");
    }
  }
}
