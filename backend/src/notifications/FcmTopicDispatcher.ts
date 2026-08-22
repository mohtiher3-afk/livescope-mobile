import { cert, getApps, initializeApp } from "firebase-admin/app";
import { getMessaging } from "firebase-admin/messaging";
import type { LiveAlertDispatcher, LiveStartedEvent } from "../webhooks/LiveEventReceiver.js";
import { AppError } from "../utils/errors.js";

type FirebaseServiceAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
};

export class FcmTopicDispatcher implements LiveAlertDispatcher {
  constructor(private readonly serviceAccountJson: string) {}

  async notifyLiveStarted(event: LiveStartedEvent): Promise<void> {
    const serviceAccount = this.readServiceAccount();
    const app = getApps().find((candidate) => candidate.name === "livescope-alerts")
      ?? initializeApp({
        credential: cert({
          projectId: serviceAccount.project_id,
          clientEmail: serviceAccount.client_email,
          privateKey: serviceAccount.private_key.replace(/\\n/g, "\n")
        })
      }, "livescope-alerts");
    const username = event.username.replace(/^@/, "");
    const topic = `livescope_live_${username.replace(/[^a-zA-Z0-9_\-.~%]/g, "_")}`;
    const title = event.title?.trim() || `${event.username} is LIVE`;

    await getMessaging(app).send({
      topic,
      data: {
        eventId: event.eventId,
        eventType: event.eventType,
        username: event.username,
        title,
        occurredAt: event.occurredAt
      },
      android: {
        priority: "high",
        notification: {
          channelId: "live_alerts"
        }
      }
    });
  }

  private readServiceAccount(): FirebaseServiceAccount {
    try {
      const parsed = JSON.parse(this.serviceAccountJson) as Partial<FirebaseServiceAccount>;
      if (!parsed.project_id || !parsed.client_email || !parsed.private_key) throw new Error("Missing Firebase service account fields");
      return parsed as FirebaseServiceAccount;
    } catch {
      throw new AppError(503, "FCM_SERVICE_ACCOUNT_INVALID", "Firebase Cloud Messaging credentials are not configured correctly.");
    }
  }
}

export class DisabledLiveAlertDispatcher implements LiveAlertDispatcher {
  async notifyLiveStarted(): Promise<void> {
    throw new AppError(503, "FCM_DISABLED", "Live alert delivery is not enabled.");
  }
}
