import type { ContentfulStatusCode } from "hono/utils/http-status";

export class ApiError extends Error {
  constructor(
    public status: ContentfulStatusCode,
    public code: string,
    message: string,
  ) {
    super(message);
  }
}

export const badRequest = (message: string, code = "BAD_REQUEST") => new ApiError(400, code, message);
export const notFound = (message = "찾을 수 없습니다.") => new ApiError(404, "NOT_FOUND", message);
export const forbidden = (message = "권한이 없습니다.") => new ApiError(403, "FORBIDDEN", message);
