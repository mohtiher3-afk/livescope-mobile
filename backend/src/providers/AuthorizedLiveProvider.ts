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
