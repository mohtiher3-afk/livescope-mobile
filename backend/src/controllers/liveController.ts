import type { Request, Response, NextFunction } from "express";
import type { LiveStatusService } from "../services/LiveStatusService.js";

export function createLiveController(service: LiveStatusService) {
  return {
    health: (_req: Request, res: Response) => {
      res.json({ status: "ok", version: "0.1.0", provider: process.env.LIVE_PROVIDER || "mock", requestId: res.locals.requestId });
    },
    account: async (req: Request, res: Response, next: NextFunction) => {
      try { res.json(await service.getAccount(String(req.params.username))); } catch (error) { next(error); }
    },
    live: async (req: Request, res: Response, next: NextFunction) => {
      try { res.json(await service.getLiveStatus(String(req.params.username))); } catch (error) { next(error); }
    }
  };
}
