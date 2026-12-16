// Supabase Edge Function: POST /functions/v1/verify-razorpay-payment
// Verifies HMAC-SHA256(order_id + "|" + payment_id, RAZORPAY_KEY_SECRET) server-side.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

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
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const keySecret = Deno.env.get("RAZORPAY_KEY_SECRET") ?? "";
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

    const body = await req.json();
    const orderId = String(body.razorpay_order_id ?? "");
    const paymentId = String(body.razorpay_payment_id ?? "");
    const signature = String(body.razorpay_signature ?? "");
    const subscriberId = String(body.subscriber_id ?? "");
    const subscriberRole = String(body.subscriber_role ?? "user");
    const planId = String(body.plan_id ?? "");
    const billingCycle = String(body.billing_cycle ?? "monthly");

    if (!orderId || !paymentId || !signature) {
      return new Response(JSON.stringify({ error: "Missing required Razorpay fields" }), {
        status: 400,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const expectedSignature = await hmacSha256Hex(keySecret, `${orderId}|${paymentId}`);
    if (expectedSignature !== signature) {
      return new Response(JSON.stringify({ verified: false, error: "Invalid payment signature" }), {
        status: 400,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    if (supabaseUrl && serviceRoleKey && subscriberId && planId) {
      const admin = createClient(supabaseUrl, serviceRoleKey);
      const now = new Date();
      const days = billingCycle === "yearly" ? 365 : 30;
      const expiresAt = new Date(now.getTime() + days * 24 * 60 * 60 * 1000).toISOString();

      await admin
        .from("subscription_payments")
        .update({
          razorpay_payment_id: paymentId,
          razorpay_signature: signature,
          status: "verified",
          verified_via: "verify_endpoint",
          verified_at: now.toISOString(),
        })
        .eq("razorpay_order_id", orderId);

      const table = subscriberRole === "company" ? "company_subscriptions" : "user_subscriptions";
      const idCol = subscriberRole === "company" ? "company_id" : "user_id";
      await admin.from(table).upsert({
        [idCol]: subscriberId,
        plan_id: planId,
        billing_cycle: billingCycle,
        status: "active",
        starts_at: now.toISOString(),
        expires_at: expiresAt,
        auto_renew: true,
        last_payment_id: paymentId,
        updated_at: now.toISOString(),
      });
    }

    return new Response(JSON.stringify({ verified: true, payment_id: paymentId, order_id: orderId }), {
      status: 200,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(JSON.stringify({ error: String(err) }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
