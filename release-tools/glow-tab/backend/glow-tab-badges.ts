const url = Deno.env.get("SUPABASE_URL");
const legacyKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
const key = legacyKey || JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") || "{}").default;
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function reply(body: unknown, status = 200) {
  return Response.json(body, { status, headers: { "Cache-Control": "no-store" } });
}

async function parse(request: Request) {
  const reader = request.body?.getReader();
  if (!reader) return null;
  let length = 0;
  let text = "";
  const decoder = new TextDecoder();
  try {
    for (;;) {
      const part = await reader.read();
      if (part.done) return JSON.parse(text + decoder.decode());
      length += part.value.length;
      if (length > 4096) {
        await reader.cancel();
        return null;
      }
      text += decoder.decode(part.value, { stream: true });
    }
  } catch {
    return null;
  } finally {
    reader.releaseLock();
  }
}

Deno.serve(async (request: Request) => {
  if (request.method !== "POST") return reply({ error: "method_not_allowed" }, 405);
  if (!url || !key) return reply({ error: "unavailable" }, 503);
  const body = await parse(request);
  if (!body || !Array.isArray(body.players) || body.players.length > 80 ||
      !body.players.every((id: unknown) => typeof id === "string" && uuidPattern.test(id)) ||
      typeof body.playing !== "boolean" ||
      ("default_on" in body && typeof body.default_on !== "boolean") ||
      ("sharing" in body && typeof body.sharing !== "boolean")) {
    return reply({ error: "invalid_request" }, 400);
  }

  const withStyles = body.want_styles === true;
  const styles = body.name_styles;
  if (styles !== undefined && (!withStyles || !Array.isArray(styles) || styles.length > 3 ||
      !styles.every((value: unknown) => typeof value === "string" &&
        /^(AURORA|RAINBOW|GOLD|EMBER|SHIMMER|PULSE|BOLD|SLANTED)$/.test(value)))) {
    return reply({ error: "invalid_request" }, 400);
  }

  const token = request.headers.get("Authorization")?.match(/^Bearer ([0-9a-f]{64})$/)?.[1];
  if (("sharing" in body || body.default_on === true || styles !== undefined) && !token) return reply({ error: "invalid_session" }, 401);
  const digest = token
    ? Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token))),
        byte => byte.toString(16).padStart(2, "0")).join("")
    : null;

  const headers: Record<string, string> = { apikey: key, "Content-Type": "application/json" };
  if (legacyKey) headers.Authorization = "Bearer " + legacyKey;
  try {
    const useDefault = body.default_on === true;
    const rpc = withStyles ? "glow_tab_badges_v3" : useDefault ? "glow_tab_badges_v2" : "glow_tab_badges_v1";
    const upstream = await fetch(url + "/rest/v1/rpc/" + rpc, {
      method: "POST",
      headers,
      body: JSON.stringify({
        token_digest: digest,
        player_ids: [...new Set(body.players)],
        sharing: body.sharing ?? null,
        playing: body.playing,
        ...(withStyles ? { default_on: useDefault, styles: styles ?? null }
          : useDefault ? { default_on: true } : {}),
      }),
      signal: AbortSignal.timeout(4500),
    });
    if (upstream.ok) return reply(await upstream.json());
  } catch {
    // The client retries presence on its next scheduled request.
  }
  return reply({ error: "unavailable" }, 503);
});
