// Supabase Edge Function: push-reg
// انسخ الملف ده في Supabase Edge Functions باسم push-reg/index.ts
// Secrets المطلوبة في Supabase:
// - FIREBASE_SERVICE_ACCOUNT  = JSON بتاع service account (سطر واحد)
// - FIREBASE_PROJECT_ID       = project id

import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function b64url(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

async function importPrivateKey(pem: string): Promise<CryptoKey> {
  const clean = pem.replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "").replace(/\s+/g, "");
  const bin = Uint8Array.from(atob(clean), (c) => c.charCodeAt(0));
  return await crypto.subtle.importKey(
    "pkcs8", bin,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false, ["sign"],
  );
}

async function getAccessToken(sa: any): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const payload = b64url(JSON.stringify({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: sa.token_uri,
    iat: now,
    exp: now + 3600,
  }));
  const data = new TextEncoder().encode(`${header}.${payload}`);
  const key = await importPrivateKey(sa.private_key);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, data);
  const jwt = `${header}.${payload}.${b64url(new Uint8Array(sig))}`;

  const res = await fetch(sa.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`,
  });
  const json = await res.json();
  if (!res.ok) throw new Error("token error: " + JSON.stringify(json));
  return json.access_token;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const body = await req.json().catch(() => ({}));
    // Webhook payload: { type, table, record, ... }
    const r = body.record ?? body;
    const team = String(r.team ?? r.team_name ?? "فريق جديد").trim() || "فريق جديد";
    const name = String(r.name ?? "").trim();
    const phone = String(r.phone ?? "").trim();
    const stage = String(r.age_stage ?? r.stage ?? "").trim();
    const leader = String(r.leader ?? r.leader_name ?? "").trim();

    const title = `تسجيل جديد: ${team}`;
    const bodyText = [
      `الفريق: ${team}${stage ? " • المرحلة: " + stage : ""}`,
      leader ? `ليدر الفريق: ${leader}` : "",
      (name || phone) ? `${name}${phone ? " — " + phone : ""}` : "",
    ].filter(Boolean).join("\n").trim() || "في تسجيل جديد وصل — افتح شوف بيانات الفريق";

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const sb = createClient(supabaseUrl, serviceKey);
    const { data: tokens, error } = await sb.from("mqs_fcm_tokens").select("token");
    if (error) throw error;
    const list = (tokens ?? []).map((x: any) => x.token).filter(Boolean);
    if (list.length === 0) {
      return new Response(JSON.stringify({ ok: true, sent: 0 }), { headers: { ...cors, "Content-Type": "application/json" } });
    }

    const sa = JSON.parse(Deno.env.get("FIREBASE_SERVICE_ACCOUNT")!);
    const projectId = Deno.env.get("FIREBASE_PROJECT_ID") || sa.project_id;
    const accessToken = await getAccessToken(sa);

    let sent = 0;
    for (const token of list) {
      const msg = {
        message: {
          token,
          data: {
            title,
            body: bodyText,
            route: "teams",
            tab: "teams",
            id: `reg_${r.id ?? Date.now()}`,
          },
          android: { priority: "HIGH" },
        },
      };
      const res = await fetch(`https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`, {
        method: "POST",
        headers: { "Authorization": `Bearer ${accessToken}`, "Content-Type": "application/json" },
        body: JSON.stringify(msg),
      });
      if (res.ok) sent++;
      else {
        // توكن بايظ/مش مسجل — نشيله
        const txt = await res.text();
        if (res.status === 404 || txt.includes("UNREGISTERED")) {
          await sb.from("mqs_fcm_tokens").delete().eq("token", token);
        }
      }
    }

    return new Response(JSON.stringify({ ok: true, sent, total: list.length }), {
      headers: { ...cors, "Content-Type": "application/json" },
    });
  } catch (e) {
    return new Response(JSON.stringify({ ok: false, error: String(e) }), {
      status: 500, headers: { ...cors, "Content-Type": "application/json" },
    });
  }
});
