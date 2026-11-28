// 서비스 이름은 admin/.env 의 VITE_APP_NAME 한 곳에서만 정합니다.
export const APP_NAME = import.meta.env.VITE_APP_NAME || "차곡";
export const API_BASE = (import.meta.env.VITE_API_BASE || "http://localhost:8787").replace(/\/$/, "");
