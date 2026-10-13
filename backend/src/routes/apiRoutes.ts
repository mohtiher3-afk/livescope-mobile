import { Router } from "express";
import type { LiveStatusService } from "../services/LiveStatusService.js";
import { createLiveController } from "../controllers/liveController.js";

export function createApiRouter(service: LiveStatusService): Router {
  const controller = createLiveController(service);
  return Router()
    .get("/health", controller.health)
    .get("/account/:username", controller.account)
    .get("/live/:username", controller.live)
    .get("/stats", (req, res) => {
      try {
        const stats = service.stats();
        res.json({ status: "ok", cache: stats });
      } catch (error) {
        res.status(500).json({ status: "error", message: "Unable to report cache statistics." });
      }
    });
}
