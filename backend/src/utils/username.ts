import { AppError } from "./errors.js";

const usernamePattern = /^[A-Za-z0-9._]{1,24}$/;

export function normalizeUsername(input: string): string {
  const username = input.trim().replace(/^@/, "").toLowerCase();
  if (!usernamePattern.test(username)) {
    throw new AppError(400, "INVALID_USERNAME", "Username must contain 1–24 letters, numbers, dots, or underscores.");
  }
  return `@${username}`;
}
