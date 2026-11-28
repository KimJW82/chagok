import { Hono } from "hono";
import { cors } from "hono/cors";
import type { AppEnv } from "./env";
import { ApiError } from "./lib/errors";
import { requireAuth } from "./auth";
import { authRoutes } from "./routes/auth";
import { orgRoutes } from "./routes/org";
import { tripRoutes } from "./routes/trips";
import { miscRoutes } from "./routes/misc";

export const app = new Hono<AppEnv>();

app.use("/api/*", async (c, next) => {
  const allowed = (c.env.CORS_ORIGINS ?? "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  return cors({
    origin: (origin) => (allowed.includes(origin) ? origin : null),
    allowHeaders: ["Authorization", "Content-Type"],
    allowMethods: ["GET", "POST", "PATCH", "DELETE", "OPTIONS"],
    maxAge: 600,
  })(c, next);
});

app.get("/api/health", (c) => c.json({ ok: true, name: c.env.APP_NAME }));

app.route("/api/auth", authRoutes);

const authed = new Hono<AppEnv>();
authed.use("*", requireAuth);
authed.route("/trips", tripRoutes);
authed.route("/", orgRoutes);
authed.route("/", miscRoutes);
app.route("/api", authed);

app.notFound((c) => c.json({ error: { code: "NOT_FOUND", message: "없는 주소입니다." } }, 404));

app.onError((err, c) => {
  if (err instanceof ApiError) {
    return c.json({ error: { code: err.code, message: err.message } }, err.status);
  }
  console.error(err);
  return c.json({ error: { code: "INTERNAL", message: "서버에서 문제가 생겼습니다. 잠시 후 다시 시도하세요." } }, 500);
});
