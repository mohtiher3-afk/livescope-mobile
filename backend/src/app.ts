import cors from "cors";
import express from "express";
import rateLimit from "express-rate-limit";
import helmet from "helmet";
import { clientAttestation } from "./middleware/auth.js";
import { errorHandler, notFound } from "./middleware/errorHandler.js";
import { requestContext } from "./middleware/requestContext.js";
import { createProvider } from "./providers/createProvider.js";
import { createApiRouter } from "./routes/apiRoutes.js";
import { LiveStatusService } from "./services/LiveStatusService.js";

export function createApp() {
  const app = express();
  const allowedOrigins = (process.env.CORS_ORIGINS || "").split(",").map((origin) => origin.trim()).filter(Boolean);
  const provider = createProvider(process.env.LIVE_PROVIDER);
  const service = new LiveStatusService(provider, Number(process.env.CACHE_TTL_SECONDS || 45));

  app.disable("x-powered-by");
  app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
  app.use(cors({ origin: allowedOrigins.length ? allowedOrigins : false, methods: ["GET"] }));
  app.use(express.json({ limit: "16kb" }));
  app.use(requestContext);
  app.use("/api", rateLimit({ windowMs: 60_000, limit: 30, standardHeaders: "draft-8", legacyHeaders: false, handler: (_req, res) => res.status(429).json({ error: { code: "RATE_LIMITED", message: "Too many requests. Please try again shortly." }, requestId: res.locals.requestId }) }));
  app.use("/api", clientAttestation(process.env.AUTH_MODE));
  app.use("/api", createApiRouter(service));
  app.use(notFound);
  app.use(errorHandler);
  return app;
}
