import cors from "cors";
import express from "express";
import rateLimit from "express-rate-limit";
import helmet from "helmet";
import { clientAttestation } from "./middleware/auth.js";
import { errorHandler, notFound } from "./middleware/errorHandler.js";
import { requestContext } from "./middleware/requestContext.js";
import { createProvider } from "./providers/createProvider.js";
import { createApiRouter } from "./routes/apiRoutes.js";
import { createLiveEventRouter } from "./routes/liveEventRoutes.js";
import { DisabledLiveAlertDispatcher, FcmTopicDispatcher } from "./notifications/FcmTopicDispatcher.js";
import { LiveAlertFanOutDispatcher } from "./notifications/LiveAlertFanOutDispatcher.js";
import { TelegramLiveAlertDispatcher } from "./notifications/TelegramLiveAlertDispatcher.js";
import { LiveStatusService } from "./services/LiveStatusService.js";
import { LiveEventReceiver } from "./webhooks/LiveEventReceiver.js";

export function createApp() {
  const app = express();
  const allowedOrigins = (process.env.CORS_ORIGINS || "").split(",").map((origin) => origin.trim()).filter(Boolean);
  const provider = createProvider(process.env.LIVE_PROVIDER);
  const service = new LiveStatusService(provider, Number(process.env.CACHE_TTL_SECONDS || 45));
  const liveWebhookEnabled = process.env.LIVE_WEBHOOK_ENABLED === "true";
  const fcmEnabled = process.env.FCM_ENABLED === "true";
  const telegramAlertsEnabled = process.env.TELEGRAM_ALERTS_ENABLED === "true";
  const enabledDispatchers = [
    fcmEnabled && process.env.FIREBASE_SERVICE_ACCOUNT_JSON
      ? new FcmTopicDispatcher(process.env.FIREBASE_SERVICE_ACCOUNT_JSON)
      : undefined,
    telegramAlertsEnabled && process.env.TELEGRAM_ALERT_BOT_TOKEN && process.env.TELEGRAM_ALERT_CHAT_ID
      ? new TelegramLiveAlertDispatcher(process.env.TELEGRAM_ALERT_BOT_TOKEN, process.env.TELEGRAM_ALERT_CHAT_ID)
      : undefined
  ].filter((dispatcher): dispatcher is FcmTopicDispatcher | TelegramLiveAlertDispatcher => dispatcher !== undefined);
  const dispatcher = enabledDispatchers.length > 0
    ? new LiveAlertFanOutDispatcher(enabledDispatchers)
    : new DisabledLiveAlertDispatcher();
  const liveEventReceiver = new LiveEventReceiver(
    {
      enabled: liveWebhookEnabled,
      signingSecret: process.env.LIVE_WEBHOOK_SECRET
    },
    dispatcher
  );

  app.disable("x-powered-by");
  app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
  app.use(cors({ origin: allowedOrigins.length ? allowedOrigins : false, methods: ["GET"] }));
  app.use(requestContext);
  app.use("/api/provider", express.raw({ type: "application/json", limit: "32kb" }), createLiveEventRouter(liveEventReceiver));
  app.use(express.json({ limit: "16kb" }));
  app.use("/api", rateLimit({ windowMs: 60_000, limit: 30, standardHeaders: "draft-8", legacyHeaders: false, handler: (_req, res) => res.status(429).json({ error: { code: "RATE_LIMITED", message: "Too many requests. Please try again shortly." }, requestId: res.locals.requestId }) }));
  app.use("/api", clientAttestation(process.env.AUTH_MODE));
  app.use("/api", createApiRouter(service));
  app.use(notFound);
  app.use(errorHandler);
  return app;
}
