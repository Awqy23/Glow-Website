const url = Deno.env.get("SUPABASE_URL");
const legacyKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") || "{}");
const key: string | undefined = legacyKey || secretKeys.default;
const actions = new Set(["register", "sync", "request", "request_name", "accept", "remove", "disconnect"]);

async function sha256(value: string) {
  const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(hash), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function response(body: unknown, status: number) {
  return Response.json(body, { status, headers: { "Cache-Control": "no-store" } });
}

async function parseBody(request: Request) {
  const bodyReader = request.body?.getReader();
  if (!bodyReader) return null;
  try {
    let count = 0;
    const decoder = new TextDecoder();
    let raw = "";
    while (true) {
      const chunk = await bodyReader.read();
      if (chunk.done) break;
      count += chunk.value.byteLength;
      if (count > 4096) {
        await bodyReader.cancel();
        return null;
      }
      raw += decoder.decode(chunk.value, { stream: true });
    }
    return JSON.parse(raw + decoder.decode());
  } catch {
    return null;
  } finally {
    bodyReader.releaseLock();
  }
}

async function verifyMinecraftProfile(token: string, data: Record<string, unknown>) {
  const { name, minecraft_uuid: uuid, skin_proof: proof } = data;
  if (typeof name !== "string" || !/^[A-Za-z0-9_]{1,16}$/.test(name) ||
    typeof uuid !== "string" || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(uuid) ||
    typeof proof !== "string" || !/^[0-9a-f]{32}$/.test(proof)) return null;

  const serverId = (await sha256("glow-public-skin-v1|" + token + "|" + proof)).slice(0, 40);
  const target = new URL("https://sessionserver.mojang.com/session/minecraft/hasJoined");
  target.searchParams.set("username", name);
  target.searchParams.set("serverId", serverId);
  try {
    const result = await fetch(target, { redirect: "error", signal: AbortSignal.timeout(2500) });
    if (result.status !== 200) return null;
    const profile = await result.json();
    if (profile.id !== uuid.replaceAll("-", "") || typeof profile.name !== "string" ||
      profile.name.toLowerCase() !== name.toLowerCase()) return null;
    return uuid;
  } catch {
    return null;
  }
}

Deno.serve(async (request) => {
  if (request.method !== "POST") return response({ error: "method_not_allowed" }, 405);
  const authorization = request.headers.get("Authorization");
  const token = authorization?.match(/^Bearer ([0-9a-f]{64})$/)?.[1];
  if (!token) return response({ error: "invalid_session" }, 401);
  const data = await parseBody(request);
  if (!data || !actions.has(data.action)) return response({ error: "invalid_request" }, 400);
  if (!key || !url) return response({ error: "unavailable" }, 503);
  // Only the deployment's edge-provided client address contributes to the signup bucket.
  const network = request.headers.get("cf-connecting-ip") || "unknown";
  const registration_bucket = data.action === "register" ? await sha256(network + "|" + key) : null;
  try {
    const headers: Record<string, string> = { apikey: key, "Content-Type": "application/json" };
    if (legacyKey) headers.Authorization = "Bearer " + legacyKey;
    const token_digest = await sha256(token);
    const sync = async (verified_uuid: string | null) => {
      const upstream = await fetch(url + "/rest/v1/rpc/glow_friends_public_skins_v1", {
        method: "POST",
        headers,
        body: JSON.stringify({ token_digest, action: data.action, data, registration_bucket, verified_uuid }),
        signal: AbortSignal.timeout(4500),
      });
      if (!upstream.ok) throw new Error("Glow Friends database unavailable");
      return upstream.json();
    };
    let result = await sync(null);
    if (result.try_skin_proof === true) {
      const verified = await verifyMinecraftProfile(token, data);
      if (verified) result = await sync(verified);
    }
    delete result.try_skin_proof;
    return response(result, result.error === "invalid_session" ? 401 : result.error ? 400 : 200);
  } catch {
    return response({ error: "unavailable" }, 503);
  }
});
