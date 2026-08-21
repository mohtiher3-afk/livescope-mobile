import "dotenv/config";
import { createApp } from "./app.js";

const port = Number(process.env.PORT || 8080);
const app = createApp();

app.listen(port, "0.0.0.0", () => {
  console.info(`LiveScope backend listening on port ${port}; provider=${process.env.LIVE_PROVIDER || "mock"}`);
});
