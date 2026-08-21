import type { NextFunction, Request, Response } from "express";
import { AppError } from "../utils/errors.js";

/**
 * Native clients must not embed a static secret. Production is deliberately fail-closed until this
 * verifier is connected to Firebase App Check or Play Integrity verification on the server.
 */
export function clientAttestation(mode: string | undefined) {
  return (req: Request, _res: Response, next: NextFunction): void => {
    if (mode !== "attestation") return next();
    const token = req.header("x-firebase-appcheck");
    if (!token || token.length < 20) {
      return next(new AppError(401, "ATTESTATION_REQUIRED", "A valid device attestation is required."));
    }
    // TODO: Verify the signed App Check / Play Integrity token with the official server SDK.
    // This placeholder must never be enabled in production without real signature verification.
    return next(new AppError(503, "ATTESTATION_NOT_CONFIGURED", "Device attestation verification is not configured."));
  };
}
