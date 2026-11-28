export interface Env {
  DB: D1Database;
  ROUTES: R2Bucket;
  JWT_SECRET: string;
  APP_NAME: string;
  INVITE_URL_BASE: string;
  CORS_ORIGINS: string;
}

export type Role = "admin" | "driver";

export interface AuthUser {
  id: string;
  companyId: string;
  role: Role;
}

export type AppEnv = {
  Bindings: Env;
  Variables: { auth: AuthUser };
};
