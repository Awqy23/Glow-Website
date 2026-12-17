const url = Deno.env.get("SUPABASE_URL");
const legacyKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
const key: string | undefined = legacyKey || JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") || "{}").default;
const apiHeaders: Record<string, string> = key ? { apikey: key } : {};
if (legacyKey) apiHeaders.Authorization = "Bearer " + legacyKey;
const limit = 6 * 1024 * 1024;
const audiences = new Set(["friends", "everyone"]);
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
type RecordValue = Record<string, unknown>;

function response(body: RecordValue, status = 200) {
  return Response.json(body, { status, headers: { "Cache-Control": "no-store" } });
}

function result(body: RecordValue) {
  const error = body.error;
  const status = !error ? 200 : error === "invalid_session" ? 401 : error === "not_found" ? 404 : 400;
  return response(body, status);
}

async function bytes(request: Request, max: number) {
  const reader = request.body?.getReader();
  if (!reader) return null;
  try {
    const chunks: Uint8Array[] = [];
    let length = 0;
    for (;;) {
      const part = await reader.read();
      if (part.done) break;
      length += part.value.byteLength;
      if (length > max) {
        await reader.cancel();
        return null;
      }
      chunks.push(part.value);
    }
    const data = new Uint8Array(length);
    let offset = 0;
    for (const chunk of chunks) {
      data.set(chunk, offset);
      offset += chunk.byteLength;
    }
    return data;
  } finally {
    reader.releaseLock();
  }
}

function videoType(video: Uint8Array) {
  if (video.length < 24) return null;
  const header = new TextDecoder().decode(video.subarray(0, 64));
  if (header.substring(4, 8) === "ftyp") return "video/mp4";
  if (video[0] === 0x1a && video[1] === 0x45 && video[2] === 0xdf && video[3] === 0xa3 &&
      header.includes("webm")) return "video/webm";
  return null;
}

function storage(path: string, method: string, init?: RequestInit) {
  return fetch(url + "/storage/v1/" + path, {
    ...init,
    method,
    headers: { ...apiHeaders, ...init?.headers },
    signal: AbortSignal.timeout(15_000),
  });
}

async function removeObject(id: string) {
  const deleted = await storage("object/glow-clips/" + id, "DELETE");
  if (deleted.ok || deleted.status === 404) return;
  throw new Error("storage_delete_failed");
}

Deno.serve(async (request) => {
  if (request.method !== "POST") return response({ error: "method_not_allowed" }, 405);
  const token = request.headers.get("Authorization")?.match(/^Bearer ([0-9a-f]{64})$/)?.[1];
  if (!token) return response({ error: "invalid_session" }, 401);
  if (!url || !key) return response({ error: "unavailable" }, 503);
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token));
  const token_digest = Array.from(new Uint8Array(digest), b => b.toString(16).padStart(2, "0")).join("");

  async function rpc(action: string, id?: string, audience?: string, ownOnly = false) {
    const upstream = await fetch(url + "/rest/v1/rpc/glow_clips_v1", {
      method: "POST",
      headers: { ...apiHeaders, "Content-Type": "application/json" },
      body: JSON.stringify({ token_digest, action, clip_id: id, audience_value: audience, own_only: ownOnly }),
      signal: AbortSignal.timeout(5000),
    });
    if (!upstream.ok) throw new Error("database_unavailable");
    return await upstream.json() as RecordValue;
  }

  try {
    if (request.headers.get("X-Glow-Action") === "upload") {
      const audience = request.headers.get("X-Glow-Audience") ?? "";
      if (!audiences.has(audience)) return response({ error: "invalid_audience" }, 400);
      // Reject unknown sessions before accepting video data.
      const account = await rpc("status");
      if (account.error) return result(account);
      if (account.premium !== true) return response({ error: "premium_required" }, 403);
      const video = await bytes(request, limit);
      if (!video) return response({ error: "clip_too_large" }, 413);
      const type = videoType(video);
      if (!type) return response({ error: "invalid_video" }, 400);
      const reservation = await rpc("reserve", undefined, audience);
      if (reservation.error) return result(reservation);
      const id = String(reservation.id);
      try {
        const uploaded = await storage("object/glow-clips/" + id, "POST", {
          headers: { "Content-Type": type, "Cache-Control": "0" },
          body: video,
        });
        if (!uploaded.ok) throw new Error("storage_upload_failed");
        const ready = await rpc("ready", id);
        if (ready.error) throw new Error("clip_publish_failed");
        return result(ready);
      } catch {
        // Keep the reservation counted if storage could not confirm the cleanup.
        try {
          await removeObject(id);
          await rpc("abort", id);
        } catch { /* Leave the pending reservation for maintenance. */ }
        return response({ error: "upload_failed" }, 503);
      }
    }

    const raw = await bytes(request, 1024);
    if (!raw) return response({ error: "invalid_request" }, 400);
    let data: RecordValue;
    try {
      data = JSON.parse(new TextDecoder().decode(raw));
      if (!data || Array.isArray(data) || typeof data !== "object") throw new Error("invalid");
    } catch { return response({ error: "invalid_request" }, 400); }

    if (data.action === "status") return result(await rpc("status"));
    if (data.action === "list") return result(await rpc("list", undefined, undefined, data.mine === true));
    if (typeof data.id !== "string" || !uuid.test(data.id)) return response({ error: "invalid_request" }, 400);
    const id = data.id;
    if (data.action === "audience" && typeof data.audience === "string" && audiences.has(data.audience)) {
      return result(await rpc("audience", id, data.audience));
    }
    if (data.action === "report") return result(await rpc("report", id));
    if (data.action === "delete") {
      const allowed = await rpc("delete_start", id);
      if (allowed.error) return result(allowed);
      await removeObject(id);
      return result(await rpc("delete_finish", id));
    }
    if (data.action === "play") {
      const allowed = await rpc("play", id);
      if (allowed.error) return result(allowed);
      const signed = await storage("object/sign/glow-clips/" + id, "POST", {
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ expiresIn: 120 }),
      });
      if (!signed.ok) throw new Error("storage_sign_failed");
      const payload = await signed.json();
      const path = payload.signedURL;
      if (typeof path !== "string" || !path.startsWith("/object/sign/glow-clips/" + id + "?")) {
        throw new Error("unexpected_storage_url");
      }
      return response({ url: url + "/storage/v1" + path });
    }
    return response({ error: "invalid_request" }, 400);
  } catch {
    return response({ error: "unavailable" }, 503);
  }
});
