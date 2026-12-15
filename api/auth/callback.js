const GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";

function getRedirectUri(req) {
  const host = req.headers["x-forwarded-host"] || req.headers.host || "sangeet-liart.vercel.app";
  const proto = req.headers["x-forwarded-proto"] || "https";
  return `${proto}://${host}/api/auth/callback`;
}

export default async function handler(req, res) {
  if (req.method !== "GET") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const { code, state, error, error_description: errorDescription } = req.query || {};

  if (error) {
    const params = new URLSearchParams({
      auth_error: String(error),
      ...(errorDescription ? { auth_error_description: String(errorDescription) } : {}),
    });
    res.setHeader("Location", `/?${params.toString()}`);
    return res.status(302).end();
  }

  if (!code) {
    const accept = String(req.headers.accept || "");
    if (accept.includes("text/html") && req.query?.format !== "json") {
      res.setHeader("Content-Type", "text/html; charset=utf-8");
      return res.status(200).send(
        '<!DOCTYPE html><html><head><meta charset="utf-8"><title>Signing in…</title></head>' +
          '<body style="background:#121212;color:#fff;font-family:sans-serif;display:flex;align-items:center;justify-content:center;height:100vh">' +
          "<p>Completing sign-in…</p>" +
          '<script>window.location.replace("/" + (window.location.hash || ""));</script>' +
          "</body></html>",
      );
    }
    return res.status(200).json({
      ok: true,
      endpoint: "/api/auth/callback",
      redirectUri: getRedirectUri(req),
      status: "ready",
    });
  }

  const clientId = process.env.GOOGLE_CLIENT_ID;
  const clientSecret = process.env.GOOGLE_CLIENT_SECRET;

  if (!clientId || !clientSecret) {
    // OAuth secrets not yet configured in Vercel env vars; redirect cleanly with state
    const params = new URLSearchParams({
      auth_status: "callback_received",
      ...(state ? { state: String(state) } : {}),
    });
    res.setHeader("Location", `/?${params.toString()}`);
    return res.status(302).end();
  }

  try {
    const tokenResp = await fetch(GOOGLE_TOKEN_URL, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        code: String(code),
        client_id: clientId,
        client_secret: clientSecret,
        redirect_uri: getRedirectUri(req),
        grant_type: "authorization_code",
      }).toString(),
    });

    if (!tokenResp.ok) {
      res.setHeader("Location", "/?auth_error=token_exchange_failed");
      return res.status(302).end();
    }

    const tokenData = await tokenResp.json();
    const hasAccessToken = Boolean(tokenData?.access_token);
    res.setHeader(
      "Set-Cookie",
      `sangeet_auth=${hasAccessToken ? "1" : "0"}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=3600`,
    );
    const params = new URLSearchParams({
      auth_status: hasAccessToken ? "connected" : "missing_token",
      ...(state ? { state: String(state) } : {}),
    });
    res.setHeader("Location", `/?${params.toString()}`);
    return res.status(302).end();
  } catch {
    res.setHeader("Location", "/?auth_error=callback_exception");
    return res.status(302).end();
  }
}
