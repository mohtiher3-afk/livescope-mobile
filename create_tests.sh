#!/usr/bin/env bash
set -euo pipefail
ANDROID="/home/ubuntu/livescope/android"

python3 - <<'PY'
from pathlib import Path
p = Path('/home/ubuntu/livescope/android/gradle/libs.versions.toml')
s = p.read_text()
s = s.replace('junit = "4.13.2"', 'junit = "4.13.2"\ncoroutines = "1.9.0"')
s = s.replace('junit = { module = "junit:junit", version.ref = "junit" }', 'junit = { module = "junit:junit", version.ref = "junit" }\nkotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }')
p.write_text(s)
p = Path('/home/ubuntu/livescope/android/app/build.gradle.kts')
s = p.read_text().replace('testImplementation(libs.junit)', 'testImplementation(libs.junit)\n    testImplementation(libs.kotlinx.coroutines.test)')
p.write_text(s)
PY

cat > "$ANDROID/app/src/test/java/com/livescope/app/UsernameValidatorTest.kt" <<'EOF_USERNAME_TEST'
package com.livescope.app

import com.livescope.app.util.UsernameValidation
import com.livescope.app.util.normalizeUsername
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameValidatorTest {
    @Test fun `normalizes leading at sign and case`() {
        val result = normalizeUsername(" @Creator.Name ")
        assertEquals("@creator.name", (result as UsernameValidation.Valid).normalized)
    }

    @Test fun `rejects unsafe characters`() {
        assertTrue(normalizeUsername("bad/name") is UsernameValidation.Invalid)
    }

    @Test fun `rejects usernames over platform-safe length`() {
        assertTrue(normalizeUsername("a".repeat(25)) is UsernameValidation.Invalid)
    }
}
EOF_USERNAME_TEST

cat > "$ANDROID/app/src/test/java/com/livescope/app/HomeViewModelTest.kt" <<'EOF_VIEWMODEL_TEST'
package com.livescope.app

import com.livescope.app.data.LiveRepository
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.Playback
import com.livescope.app.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `valid search exposes backend live result`() = runTest {
        val viewModel = HomeViewModel(FakeLiveRepository())
        viewModel.updateQuery("@playable_demo")
        viewModel.checkLive()
        advanceUntilIdle()

        assertEquals("@playable_demo", viewModel.uiState.value.result?.username)
        assertNotNull(viewModel.uiState.value.result)
    }
}

private class FakeLiveRepository : LiveRepository {
    override suspend fun checkLive(username: String): Result<LiveStatus> = Result.success(
        LiveStatus(username, "Demo", null, true, "Demo", 1, null, Instant.now(), null, Instant.now(), Playback(false))
    )
    override fun observeFavorites(): Flow<List<FavoriteAccountEntity>> = emptyFlow()
    override fun observeHistory(): Flow<List<SearchHistoryEntity>> = emptyFlow()
    override suspend fun saveFavorite(status: LiveStatus, notificationsEnabled: Boolean) = Unit
    override suspend fun removeFavorite(username: String) = Unit
    override suspend fun toggleNotifications(username: String, enabled: Boolean) = Unit
    override suspend fun clearHistory() = Unit
}
EOF_VIEWMODEL_TEST

cat > "/home/ubuntu/livescope/backend/tests/api.test.ts" <<'EOF_API_TEST'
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
EOF_API_TEST
