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
