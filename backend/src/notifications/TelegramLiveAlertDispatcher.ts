import { AppError } from "../utils/errors.js";
import type { LiveAlertDispatcher, LiveStartedEvent } from "../webhooks/LiveEventReceiver.js";

type TelegramResponse = {
  ok?: boolean;
  description?: string;
};

export class TelegramLiveAlertDispatcher implements LiveAlertDispatcher {
  constructor(
    private readonly botToken: string,
    private readonly chatId: string
  ) {}

  async notifyLiveStarted(event: LiveStartedEvent): Promise<void> {
    const title = event.title?.trim() || "TikTok LIVE started";
    const text = [
      "🔴 TikTok LIVE بدأ الآن",
      `الحساب: ${event.username}`,
      `العنوان: ${title}`,
      `الرابط: https://www.tiktok.com/${event.username}/live`
    ].join("\n");

    let response: Response;
    try {
      response = await fetch(`https://api.telegram.org/bot${encodeURIComponent(this.botToken)}/sendMessage`, {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({
          chat_id: this.chatId,
          text,
          disable_web_page_preview: true
        }),
        signal: AbortSignal.timeout(10_000)
      });
    } catch {
      throw new AppError(503, "TELEGRAM_DELIVERY_FAILED", "Telegram live alert delivery could not be completed.");
    }

    const payload = await response.json().catch(() => ({})) as TelegramResponse;
    if (!response.ok || payload.ok !== true) {
      throw new AppError(503, "TELEGRAM_DELIVERY_FAILED", payload.description || "Telegram rejected the live alert message.");
    }
  }
}
