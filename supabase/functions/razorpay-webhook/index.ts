// Supabase Edge Function: POST /functions/v1/razorpay-webhook
// Authoritative webhook activation for Razorpay payment.captured events.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

async function hmacSha256Hex(secret: string, message: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(message));
  return Array.from(new Uint8Array(sig))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

serve(async (req) => {
  try {
    const webhookSecret = Deno.env.get("RAZORPAY_WEBHOOK_SECRET") ?? Deno.env.get("RAZORPAY_KEY_SECRET") ?? "";
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

    const rawBody = await req.text();
    const signature = req.headers.get("x-razorpay-signature") ?? "";
    const expected = await hmacSha256Hex(webhookSecret, rawBody);

    if (!signature || expected !== signature) {
      return new Response(JSON.stringify({ error: "Invalid webhook signature" }), { status: 400 });
    }

    const event = JSON.parse(rawBody);
    if (event.event === "payment.captured" && supabaseUrl && serviceRoleKey) {
      const payment = event.payload?.payment?.entity;
      const orderId = payment?.order_id;
      const paymentId = payment?.id;
      if (orderId && paymentId) {
        const admin = createClient(supabaseUrl, serviceRoleKey);
        const now = new Date();
        const { data: paymentRow } = await admin
          .from("subscription_payments")
          .update({
            razorpay_payment_id: paymentId,
            status: "verified",
            verified_via: "webhook",
            verified_at: now.toISOString(),
          })
          .eq("razorpay_order_id", orderId)
          .select()
          .maybeSingle();

        if (paymentRow) {
          const table = paymentRow.subscriber_role === "company" ? "company_subscriptions" : "user_subscriptions";
          const idCol = paymentRow.subscriber_role === "company" ? "company_id" : "user_id";
          const expiresAt = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000).toISOString();
          await admin.from(table).upsert({
            [idCol]: paymentRow.subscriber_id,
            plan_id: paymentRow.plan_id,
            billing_cycle: "monthly",
            status: "active",
            starts_at: now.toISOString(),
            expires_at: expiresAt,
            auto_renew: true,
            last_payment_id: paymentId,
            updated_at: now.toISOString(),
          });
        }
      }
    }

    return new Response(JSON.stringify({ ok: true }), { status: 200 });
  } catch (err) {
    return new Response(JSON.stringify({ error: String(err) }), { status: 500 });
  }
});
