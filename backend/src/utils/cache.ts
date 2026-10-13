type CacheEntry<T> = { value: T; expiresAt: number };

/**
 * Development cache. Replace with a shared Redis adapter before multi-instance production use.
 * Thread-safe under the Node.js single-threaded event loop: all operations remain atomic
 * because no await happens inside a single cache method.
 */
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

  has(key: string): boolean {
    return this.get(key) !== undefined;
  }

  delete(key: string): boolean {
    return this.entries.delete(key);
  }

  clear(): void { this.entries.clear(); }

  /** عدد الإدخالات غير المنتهية (غير المنتهية الصلاحية) حاليًا. */
  size(): number {
    let count = 0;
    for (const entry of this.entries.values()) {
      if (Date.now() < entry.expiresAt) count++;
    }
    return count;
  }
}
