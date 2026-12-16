// Supabase Edge Function: POST /functions/v1/create-razorpay-order
// Creates a Razorpay order server-side using RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET from environment variables.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const keyId = Deno.env.get("RAZORPAY_KEY_ID") ?? "";
    const keySecret = Deno.env.get("RAZORPAY_KEY_SECRET") ?? "";
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

    if (!keyId || !keySecret) {
      return new Response(JSON.stringify({ error: "Razorpay credentials not configured" }), {
        status: 401,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const body = await req.json();
    const amount = Number(body.amount ?? 0);
    const currency = String(body.currency ?? "INR");
    const receipt = String(body.receipt ?? `ecovision_${Date.now()}`);
    const subscriberId = String(body.subscriber_id ?? "");
    const subscriberRole = String(body.subscriber_role ?? "user");
    const planId = String(body.plan_id ?? "");

    if (!Number.isFinite(amount) || amount < 100) {
      return new Response(JSON.stringify({ error: "Minimum amount is 100 paise" }), {
        status: 400,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const basicAuth = btoa(`${keyId}:${keySecret}`);
    const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        Authorization: `Basic ${basicAuth}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ amount, currency, receipt }),
    });

    if (rzpRes.status === 401) {
      return new Response(JSON.stringify({ error: "Razorpay authentication failed" }), {
        status: 401,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }
    if (!rzpRes.ok) {
      const errText = await rzpRes.text();
      return new Response(JSON.stringify({ error: "Razorpay order creation failed", details: errText }), {
        status: 500,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const orderData = await rzpRes.json();

    if (supabaseUrl && serviceRoleKey && subscriberId && planId) {
      const admin = createClient(supabaseUrl, serviceRoleKey);
      await admin.from("subscription_payments").insert({
        subscriber_id: subscriberId,
        subscriber_role: subscriberRole,
        plan_id: planId,
        razorpay_order_id: orderData.id,
        amount_paise: orderData.amount,
        currency: orderData.currency,
        status: "created",
        verified_via: "pending",
      });
    }

    return new Response(
      JSON.stringify({
        order_id: orderData.id,
        amount: orderData.amount,
        currency: orderData.currency,
        key_id: keyId,
      }),
      { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  } catch (err) {
    return new Response(JSON.stringify({ error: String(err) }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
