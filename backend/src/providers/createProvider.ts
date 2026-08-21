import type { LiveProvider } from "./LiveProvider.js";
import { AuthorizedLiveProvider } from "./AuthorizedLiveProvider.js";
import { MockLiveProvider } from "./MockLiveProvider.js";

export function createProvider(kind: string | undefined): LiveProvider {
  return kind === "authorized" ? new AuthorizedLiveProvider() : new MockLiveProvider();
}
