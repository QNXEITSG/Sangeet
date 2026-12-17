import { getSupabaseConfig, setCors } from "./_supabase.js";

export default async function handler(req, res) {
  setCors(res, "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });

  const cfg = getSupabaseConfig();
  if (!cfg.configured) {
    return res.status(200).json({
      configured: false,
      reason: "SUPABASE_URL, SUPABASE_ANON_KEY, or SUPABASE_SERVICE_ROLE_KEY is missing.",
    });
  }

  return res.status(200).json({
    configured: true,
    supabaseUrl: cfg.url,
    supabaseAnonKey: cfg.anonKey,
  });
}
