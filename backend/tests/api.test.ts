import request from "supertest";
import { beforeEach, describe, expect, it } from "vitest";
import { createApp } from "../src/app.js";

beforeEach(() => {
  process.env.LIVE_PROVIDER = "mock";
  process.env.AUTH_MODE = "development";
  process.env.CACHE_TTL_SECONDS = "10";
});

describe("LiveScope API", () => {
  it("returns health metadata without sensitive configuration", async () => {
    const response = await request(createApp()).get("/api/health");
    expect(response.status).toBe(200);
    expect(response.body).toMatchObject({ status: "ok", provider: "mock" });
    expect(response.body).not.toHaveProperty("secrets");
  });

  it("returns a clear live-without-playback result", async () => {
    const response = await request(createApp()).get("/api/live/sample_live");
    expect(response.status).toBe(200);
    expect(response.body).toMatchObject({ username: "@sample_live", isLive: true, playback: { available: false } });
  });

  it("rejects invalid usernames", async () => {
    const response = await request(createApp()).get("/api/live/bad%2Fname");
    expect(response.status).toBe(400);
    expect(response.body.error.code).toBe("INVALID_USERNAME");
  });

  it("returns a mock playable HLS demonstration only when selected", async () => {
    const response = await request(createApp()).get("/api/live/playable_demo");
    expect(response.status).toBe(200);
    expect(response.body.playback).toMatchObject({ available: true });
    expect(response.body.playback.url).toMatch(/^https:\/\//);
  });

  it("represents unavailable accounts with a 404 response", async () => {
    const response = await request(createApp()).get("/api/live/missing_user");
    expect(response.status).toBe(404);
    expect(response.body.error.code).toBe("ACCOUNT_NOT_FOUND");
  });
});
