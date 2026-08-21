#!/usr/bin/env bash
set -euo pipefail
ROOT="/home/ubuntu/livescope/backend"

cat > "$ROOT/package.json" <<'EOF_PACKAGE'
{
  "name": "livescope-backend",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "scripts": {
    "dev": "tsx watch src/server.ts",
    "build": "tsc -p tsconfig.json",
    "start": "node dist/server.js",
    "test": "vitest run",
    "test:watch": "vitest"
  },
  "engines": { "node": ">=20" },
  "dependencies": {
    "cors": "^2.8.5",
    "dotenv": "^16.4.7",
    "express": "^4.21.2",
    "express-rate-limit": "^7.5.0",
    "helmet": "^8.0.0",
    "zod": "^3.24.1"
  },
  "devDependencies": {
    "@types/cors": "^2.8.17",
    "@types/express": "^5.0.0",
    "@types/node": "^22.10.5",
    "supertest": "^7.0.0",
    "tsx": "^4.19.2",
    "typescript": "^5.7.2",
    "vitest": "^2.1.8"
  }
}
EOF_PACKAGE

cat > "$ROOT/tsconfig.json" <<'EOF_TSCONFIG'
{
  "compilerOptions": {
    "target": "ES2022",
    "module": "NodeNext",
    "moduleResolution": "NodeNext",
    "rootDir": "src",
    "outDir": "dist",
    "strict": true,
    "esModuleInterop": true,
    "skipLibCheck": true,
    "forceConsistentCasingInFileNames": true,
    "declaration": true,
    "sourceMap": true
  },
  "include": ["src/**/*.ts"],
  "exclude": ["node_modules", "dist", "tests"]
}
EOF_TSCONFIG

cat > "$ROOT/.env.example" <<'EOF_ENV'
# Runtime
NODE_ENV=development
PORT=8080
LOG_LEVEL=info

# Provider. "mock" is safe and default for development. "authorized" intentionally needs a
# legitimate provider implementation; it makes no undocumented TikTok calls.
LIVE_PROVIDER=mock
CACHE_TTL_SECONDS=45

# Security. In development this backend accepts local app requests without a secret.
# In production, set AUTH_MODE=attestation and replace the verifier implementation with a real
# Firebase App Check / Play Integrity verification service. Do not put secret API keys in the APK.
AUTH_MODE=development
CORS_ORIGINS=https://app.example.com

# Monitoring stays disabled unless a legitimate provider and an FCM dispatcher are configured.
MONITORING_ENABLED=false
MONITORING_INTERVAL_MINUTES=10
EOF_ENV

cat > "$ROOT/src/models/live.ts" <<'EOF_MODELS'
export type Playback = {
  available: boolean;
  url?: string;
  reason?: string;
};

export type Account = {
  username: string;
  displayName?: string;
  profileImage?: string;
  sourceUrl?: string;
  lastCheckedAt: string;
};

export type LiveStatus = Account & {
  isLive: boolean;
  title?: string;
  viewerCount?: number;
  category?: string;
  startedAt?: string;
  playback: Playback;
};

export type ProviderName = "mock" | "authorized";
EOF_MODELS

cat > "$ROOT/src/utils/errors.ts" <<'EOF_ERRORS'
export class AppError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly retryAfterSeconds?: number
  ) {
    super(message);
    this.name = "AppError";
  }
}

export class ProviderUnavailableError extends AppError {
  constructor(message = "The live data provider is unavailable.") {
    super(503, "PROVIDER_UNAVAILABLE", message);
  }
}

export class AccountNotFoundError extends AppError {
  constructor() {
    super(404, "ACCOUNT_NOT_FOUND", "The requested public account was not found.");
  }
}
EOF_ERRORS

cat > "$ROOT/src/utils/username.ts" <<'EOF_USERNAME'
import { AppError } from "./errors.js";

const usernamePattern = /^[A-Za-z0-9._]{1,24}$/;

export function normalizeUsername(input: string): string {
  const username = input.trim().replace(/^@/, "").toLowerCase();
  if (!usernamePattern.test(username)) {
    throw new AppError(400, "INVALID_USERNAME", "Username must contain 1–24 letters, numbers, dots, or underscores.");
  }
  return `@${username}`;
}
EOF_USERNAME

cat > "$ROOT/src/utils/cache.ts" <<'EOF_CACHE'
type CacheEntry<T> = { value: T; expiresAt: number };

/** Development cache. Replace with a shared Redis adapter before multi-instance production use. */
export class TimedCache<T> {
  private readonly entries = new Map<string, CacheEntry<T>>();

  constructor(private readonly ttlMs: number) {}

  get(key: string): T | undefined {
    const entry = this.entries.get(key);
    if (!entry) return undefined;
    if (Date.now() >= entry.expiresAt) {
      this.entries.delete(key);
      return undefined;
    }
    return entry.value;
  }

  set(key: string, value: T): void {
    this.entries.set(key, { value, expiresAt: Date.now() + this.ttlMs });
  }

  clear(): void { this.entries.clear(); }
}
EOF_CACHE

cat > "$ROOT/src/providers/LiveProvider.ts" <<'EOF_PROVIDER'
import type { Account, LiveStatus, ProviderName } from "../models/live.js";

/**
 * Boundary around the only component allowed to access a legitimate public-data integration.
 * Implementations must never obtain cookies, credentials, or bypass platform controls.
 */
export interface LiveProvider {
  readonly name: ProviderName;
  getAccount(username: string): Promise<Account>;
  getLiveStatus(username: string): Promise<LiveStatus>;
}
EOF_PROVIDER

cat > "$ROOT/src/providers/MockLiveProvider.ts" <<'EOF_MOCK'
import type { Account, LiveStatus } from "../models/live.js";
import { AccountNotFoundError, ProviderUnavailableError } from "../utils/errors.js";
import type { LiveProvider } from "./LiveProvider.js";

const now = () => new Date().toISOString();
const avatar = (username: string) => `https://api.dicebear.com/9.x/initials/svg?seed=${encodeURIComponent(username)}`;

/**
 * Local, explicit development data. It does not access TikTok. The optional HLS URL is an openly
 * published Mux test stream and exists solely to exercise the Media3 player, never as TikTok data.
 */
export class MockLiveProvider implements LiveProvider {
  readonly name = "mock" as const;

  async getAccount(username: string): Promise<Account> {
    if (username === "@missing_user") throw new AccountNotFoundError();
    if (username === "@network_error") throw new ProviderUnavailableError("Mock network failure requested.");
    return {
      username,
      displayName: username === "@offline_creator" ? "Offline Creator" : "Sample Live Creator",
      profileImage: avatar(username),
      sourceUrl: `https://www.tiktok.com/${username}`,
      lastCheckedAt: now()
    };
  }

  async getLiveStatus(username: string): Promise<LiveStatus> {
    const account = await this.getAccount(username);
    if (username === "@offline_creator") {
      return { ...account, isLive: false, playback: { available: false, reason: "Account is currently offline." } };
    }
    if (username === "@playable_demo") {
      return {
        ...account,
        isLive: true,
        title: "Mock HLS playback demonstration",
        viewerCount: 125,
        category: "Development",
        startedAt: new Date(Date.now() - 20 * 60_000).toISOString(),
        playback: { available: true, url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8" }
      };
    }
    return {
      ...account,
      isLive: true,
      title: "Public LIVE detected — mock data",
      viewerCount: 12458,
      category: "Technology",
      startedAt: new Date(Date.now() - 35 * 60_000).toISOString(),
      playback: { available: false, reason: "Authorized playback source unavailable." }
    };
  }
}
EOF_MOCK

cat > "$ROOT/src/providers/AuthorizedLiveProvider.ts" <<'EOF_AUTH_PROVIDER'
import type { Account, LiveStatus } from "../models/live.js";
import { ProviderUnavailableError } from "../utils/errors.js";
import type { LiveProvider } from "./LiveProvider.js";

/**
 * Intentional safety stub. Connect a vendor only after legal/contractual approval and then validate
 * that every returned playback URL is an authorized source. Never add undocumented platform calls.
 */
export class AuthorizedLiveProvider implements LiveProvider {
  readonly name = "authorized" as const;

  async getAccount(_username: string): Promise<Account> {
    throw new ProviderUnavailableError("An authorized live-data provider has not been configured.");
  }

  async getLiveStatus(_username: string): Promise<LiveStatus> {
    throw new ProviderUnavailableError("An authorized live-data provider has not been configured.");
  }
}
EOF_AUTH_PROVIDER

cat > "$ROOT/src/providers/createProvider.ts" <<'EOF_FACTORY'
import type { LiveProvider } from "./LiveProvider.js";
import { AuthorizedLiveProvider } from "./AuthorizedLiveProvider.js";
import { MockLiveProvider } from "./MockLiveProvider.js";

export function createProvider(kind: string | undefined): LiveProvider {
  return kind === "authorized" ? new AuthorizedLiveProvider() : new MockLiveProvider();
}
EOF_FACTORY

cat > "$ROOT/src/services/LiveStatusService.ts" <<'EOF_SERVICE'
import type { Account, LiveStatus } from "../models/live.js";
import type { LiveProvider } from "../providers/LiveProvider.js";
import { TimedCache } from "../utils/cache.js";
import { normalizeUsername } from "../utils/username.js";

export class LiveStatusService {
  private readonly accountCache: TimedCache<Account>;
  private readonly liveCache: TimedCache<LiveStatus>;

  constructor(private readonly provider: LiveProvider, ttlSeconds: number) {
    const ttlMs = Math.max(5, ttlSeconds) * 1_000;
    this.accountCache = new TimedCache<Account>(ttlMs);
    this.liveCache = new TimedCache<LiveStatus>(ttlMs);
  }

  async getAccount(input: string): Promise<Account> {
    const username = normalizeUsername(input);
    return this.accountCache.get(username) ?? await this.fetchAccount(username);
  }

  async getLiveStatus(input: string): Promise<LiveStatus> {
    const username = normalizeUsername(input);
    return this.liveCache.get(username) ?? await this.fetchLiveStatus(username);
  }

  private async fetchAccount(username: string): Promise<Account> {
    const account = await this.provider.getAccount(username);
    this.accountCache.set(username, account);
    return account;
  }

  private async fetchLiveStatus(username: string): Promise<LiveStatus> {
    const status = await this.provider.getLiveStatus(username);
    // Any provider returning a non-https URL is prevented from exposing it to Android clients.
    if (status.playback.url && !status.playback.url.startsWith("https://")) {
      status.playback = { available: false, reason: "Playback source rejected by security policy." };
    }
    this.liveCache.set(username, status);
    return status;
  }
}
EOF_SERVICE

cat > "$ROOT/src/services/MonitoringService.ts" <<'EOF_MONITORING'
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
EOF_MONITORING

cat > "$ROOT/src/middleware/requestContext.ts" <<'EOF_CONTEXT'
import type { NextFunction, Request, Response } from "express";
import { randomUUID } from "node:crypto";

export function requestContext(req: Request, res: Response, next: NextFunction): void {
  const requestId = req.header("x-request-id")?.slice(0, 100) || randomUUID();
  res.locals.requestId = requestId;
  res.setHeader("x-request-id", requestId);
  next();
}
EOF_CONTEXT

cat > "$ROOT/src/middleware/auth.ts" <<'EOF_AUTH'
import type { NextFunction, Request, Response } from "express";
import { AppError } from "../utils/errors.js";

/**
 * Native clients must not embed a static secret. Production is deliberately fail-closed until this
 * verifier is connected to Firebase App Check or Play Integrity verification on the server.
 */
export function clientAttestation(mode: string | undefined) {
  return (req: Request, _res: Response, next: NextFunction): void => {
    if (mode !== "attestation") return next();
    const token = req.header("x-firebase-appcheck");
    if (!token || token.length < 20) {
      return next(new AppError(401, "ATTESTATION_REQUIRED", "A valid device attestation is required."));
    }
    // TODO: Verify the signed App Check / Play Integrity token with the official server SDK.
    // This placeholder must never be enabled in production without real signature verification.
    return next(new AppError(503, "ATTESTATION_NOT_CONFIGURED", "Device attestation verification is not configured."));
  };
}
EOF_AUTH

cat > "$ROOT/src/middleware/errorHandler.ts" <<'EOF_ERROR_HANDLER'
import type { NextFunction, Request, Response } from "express";
import { AppError } from "../utils/errors.js";

export function notFound(_req: Request, res: Response): void {
  res.status(404).json({ error: { code: "ROUTE_NOT_FOUND", message: "Route not found." }, requestId: res.locals.requestId });
}

export function errorHandler(error: unknown, _req: Request, res: Response, _next: NextFunction): void {
  const appError = error instanceof AppError ? error : new AppError(500, "INTERNAL_ERROR", "An unexpected error occurred.");
  if (appError.retryAfterSeconds) res.setHeader("Retry-After", String(appError.retryAfterSeconds));
  res.status(appError.status).json({
    error: { code: appError.code, message: appError.message },
    requestId: res.locals.requestId
  });
}
EOF_ERROR_HANDLER

cat > "$ROOT/src/controllers/liveController.ts" <<'EOF_CONTROLLER'
import type { Request, Response, NextFunction } from "express";
import type { LiveStatusService } from "../services/LiveStatusService.js";

export function createLiveController(service: LiveStatusService) {
  return {
    health: (_req: Request, res: Response) => {
      res.json({ status: "ok", version: "0.1.0", provider: process.env.LIVE_PROVIDER || "mock", requestId: res.locals.requestId });
    },
    account: async (req: Request, res: Response, next: NextFunction) => {
      try { res.json(await service.getAccount(req.params.username)); } catch (error) { next(error); }
    },
    live: async (req: Request, res: Response, next: NextFunction) => {
      try { res.json(await service.getLiveStatus(req.params.username)); } catch (error) { next(error); }
    }
  };
}
EOF_CONTROLLER

cat > "$ROOT/src/routes/apiRoutes.ts" <<'EOF_ROUTES'
import { Router } from "express";
import type { LiveStatusService } from "../services/LiveStatusService.js";
import { createLiveController } from "../controllers/liveController.js";

export function createApiRouter(service: LiveStatusService): Router {
  const controller = createLiveController(service);
  return Router()
    .get("/health", controller.health)
    .get("/account/:username", controller.account)
    .get("/live/:username", controller.live);
}
EOF_ROUTES

cat > "$ROOT/src/app.ts" <<'EOF_APP_TS'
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
EOF_APP_TS

cat > "$ROOT/src/server.ts" <<'EOF_SERVER'
import "dotenv/config";
import { createApp } from "./app.js";

const port = Number(process.env.PORT || 8080);
const app = createApp();

app.listen(port, "0.0.0.0", () => {
  console.info(`LiveScope backend listening on port ${port}; provider=${process.env.LIVE_PROVIDER || "mock"}`);
});
EOF_SERVER
