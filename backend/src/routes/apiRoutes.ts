import { Router } from "express";
import type { LiveStatusService } from "../services/LiveStatusService.js";
import { createLiveController } from "../controllers/liveController.js";

export function createApiRouter(service: LiveStatusService): Router {
  const controller = createLiveController(service);
  return Router()
    .get("/health", controller.health)
    .get("/account/:username", controller.account)
    .get("/live/:username", controller.live);
}
