package com.livescope.app.util

import com.livescope.app.domain.LiveStatus
import java.util.concurrent.ConcurrentHashMap

/**
 * تخزين مؤقت محلي بسيط آمن على مستوى الخيوط (thread-safe) لحالات البث المباشر.
 * يخزّن القيمة مع ختم زمني ونهاية صلاحية (TTL) لتجنّب الطلبات المتكررة
 * وتحسين استجابة الواجهة عند فشل الشبكة.
 */
class LiveStatusCache {
    private val entries = ConcurrentHashMap<String, CacheEntry>()

    fun get(username: String): CacheEntry<LiveStatus>? = entries[username]

    fun put(username: String, status: LiveStatus, ttlSeconds: Long) {
        entries[username] = CacheEntry(status, System.currentTimeMillis() + ttlSeconds * 1_000L)
    }

    fun isStale(username: String, maxAgeSeconds: Long): Boolean {
        val entry = entries[username] ?: return true
        return System.currentTimeMillis() - entry.timestamp > maxAgeSeconds * 1_000L
    }

    fun clear() { entries.clear() }

    internal data class CacheEntry<T>(val data: T, val timestamp: Long)
}
