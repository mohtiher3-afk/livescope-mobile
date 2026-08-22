import { Router } from "express";
import type { LiveEventReceiver } from "../webhooks/LiveEventReceiver.js";

export function createLiveEventRouter(receiver: LiveEventReceiver): Router {
  const router = Router();

  router.post("/live-event", async (req, res, next) => {
    try {
      if (!Buffer.isBuffer(req.body)) {
        res.status(400).json({ error: { code: "INVALID_EVENT_BODY", message: "The live event body must be raw JSON bytes." } });
        return;
      }
      const result = await receiver.receive(req.body, req.header("x-livescope-signature") ?? undefined);
      res.status(200).json({ accepted: true, duplicate: result.duplicate, username: result.username });
    } catch (error) {
      next(error);
    }
  });

  return router;
}
