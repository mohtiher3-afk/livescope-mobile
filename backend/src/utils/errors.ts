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
