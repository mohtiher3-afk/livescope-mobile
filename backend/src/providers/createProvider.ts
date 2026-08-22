import type { LiveProvider } from "./LiveProvider.js";
import { AuthorizedLiveProvider } from "./AuthorizedLiveProvider.js";
import { MockLiveProvider } from "./MockLiveProvider.js";
import { DisabledTikToolsLiveProvider, TikToolsLiveProvider } from "./TikToolsLiveProvider.js";

export function createProvider(kind: string | undefined): LiveProvider {
  if (kind === "authorized") return new AuthorizedLiveProvider();
  if (kind === "tiktools") {
    const apiKey = process.env.TIKTOOLS_API_KEY;
    return apiKey ? new TikToolsLiveProvider(apiKey) : new DisabledTikToolsLiveProvider();
  }
  return new MockLiveProvider();
}
