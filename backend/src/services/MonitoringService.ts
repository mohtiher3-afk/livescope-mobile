import type { LiveStatus } from "../models/live.js";
import type { LiveStatusService } from "./LiveStatusService.js";

export interface NotificationDispatcher {
  notifyLive(username: string, status: LiveStatus): Promise<void>;
}

/**
 * Scheduler primitive only. It is not started by server.ts. Production must supply a legitimate
 * provider, persistent subscription store, outbound FCM dispatcher, rate budgets, and an operator
 * selected interval. The service uses exponential backoff for transient failures.
 */
export class MonitoringService {
  private timer: NodeJS.Timeout | undefined;
  private backoffMultiplier = 1;

  constructor(
    private readonly liveService: LiveStatusService,
    private readonly dispatcher: NotificationDispatcher,
    private readonly getUsernames: () => Promise<string[]>,
    private readonly intervalMinutes: number
  ) {}

  start(): void {
    if (this.timer) return;
    this.scheduleNext(0);
  }

  stop(): void {
    if (this.timer) clearTimeout(this.timer);
    this.timer = undefined;
  }

  private scheduleNext(delayMs: number): void {
    this.timer = setTimeout(async () => {
      try {
        for (const username of await this.getUsernames()) {
          const status = await this.liveService.getLiveStatus(username);
          if (status.isLive) await this.dispatcher.notifyLive(username, status);
        }
        this.backoffMultiplier = 1;
      } catch {
        this.backoffMultiplier = Math.min(this.backoffMultiplier * 2, 8);
      } finally {
        this.scheduleNext(Math.max(5, this.intervalMinutes) * 60_000 * this.backoffMultiplier);
      }
    }, delayMs);
  }
}
