import type { NextFunction, Request, Response } from "express";
import { AppError } from "../utils/errors.js";

export function notFound(_req: Request, res: Response): void {
  res.status(404).json({ error: { code: "ROUTE_NOT_FOUND", message: "Route not found." }, requestId: res.locals.requestId });
}

export function errorHandler(error: unknown, _req: Request, res: Response, _next: NextFunction): void {
  const appError = error instanceof AppError ? error : new AppError(500, "INTERNAL_ERROR", "An unexpected error occurred.");
  if (appError.retryAfterSeconds) res.setHeader("Retry-After", String(appError.retryAfterSeconds));
  res.status(appError.status).json({
    error: { code: appError.code, message: appError.message },
    requestId: res.locals.requestId
  });
}
