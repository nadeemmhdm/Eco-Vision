-- EcoVision Subscriptions, Feature Limits, Payments & Commissions Schema
-- Single source of truth in Supabase with Row Level Security (RLS)

CREATE TABLE IF NOT EXISTS public.subscription_plans (
    id TEXT PRIMARY KEY,
    code TEXT UNIQUE NOT NULL,
    name TEXT NOT NULL,
    target_role TEXT NOT NULL CHECK (target_role IN ('user', 'company')),
    badge TEXT,
    description TEXT NOT NULL DEFAULT '',
    monthly_price_inr NUMERIC(10, 2) NOT NULL DEFAULT 0,
    yearly_price_inr NUMERIC(10, 2) NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.plan_features (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plan_id TEXT NOT NULL REFERENCES public.subscription_plans(id) ON DELETE CASCADE,
    feature_key TEXT NOT NULL,
    feature_label TEXT NOT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    usage_limit INT,
    UNIQUE(plan_id, feature_key)
);

CREATE TABLE IF NOT EXISTS public.user_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id TEXT NOT NULL,
    plan_id TEXT NOT NULL REFERENCES public.subscription_plans(id),
    billing_cycle TEXT NOT NULL DEFAULT 'monthly' CHECK (billing_cycle IN ('monthly', 'yearly', 'promotional')),
    status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'expired', 'cancelled', 'pending')),
    starts_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    auto_renew BOOLEAN NOT NULL DEFAULT TRUE,
    is_promotional BOOLEAN NOT NULL DEFAULT FALSE,
    last_payment_id TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.company_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id TEXT NOT NULL,
    plan_id TEXT NOT NULL REFERENCES public.subscription_plans(id),
    billing_cycle TEXT NOT NULL DEFAULT 'monthly' CHECK (billing_cycle IN ('monthly', 'yearly', 'promotional')),
    status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'expired', 'cancelled', 'pending')),
    starts_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    auto_renew BOOLEAN NOT NULL DEFAULT TRUE,
    is_promotional BOOLEAN NOT NULL DEFAULT FALSE,
    last_payment_id TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.subscription_payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscriber_id TEXT NOT NULL,
    subscriber_role TEXT NOT NULL CHECK (subscriber_role IN ('user', 'company')),
    plan_id TEXT NOT NULL REFERENCES public.subscription_plans(id),
    razorpay_order_id TEXT NOT NULL,
    razorpay_payment_id TEXT,
    razorpay_signature TEXT,
    amount_paise INT NOT NULL CHECK (amount_paise >= 100),
    currency TEXT NOT NULL DEFAULT 'INR',
    status TEXT NOT NULL DEFAULT 'created' CHECK (status IN ('created', 'verified', 'failed', 'refunded')),
    verified_via TEXT NOT NULL DEFAULT 'pending' CHECK (verified_via IN ('pending', 'verify_endpoint', 'webhook')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    verified_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS public.subscription_usage (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscriber_id TEXT NOT NULL,
    feature_key TEXT NOT NULL,
    usage_count INT NOT NULL DEFAULT 0,
    period_start TIMESTAMPTZ NOT NULL DEFAULT date_trunc('month', NOW()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(subscriber_id, feature_key, period_start)
);

CREATE TABLE IF NOT EXISTS public.platform_commissions (
    id TEXT PRIMARY KEY DEFAULT 'default',
    bulk_order_commission_percent NUMERIC(5, 2) NOT NULL DEFAULT 5.00,
    subscriptions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Enable Row Level Security (RLS)
ALTER TABLE public.subscription_plans ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.plan_features ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.company_subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.subscription_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.subscription_usage ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.platform_commissions ENABLE ROW LEVEL SECURITY;

-- Public read for active plans, features, and commission config
CREATE POLICY "Plans readable by all" ON public.subscription_plans FOR SELECT USING (TRUE);
CREATE POLICY "Plan features readable by all" ON public.plan_features FOR SELECT USING (TRUE);
CREATE POLICY "Commissions readable by all" ON public.platform_commissions FOR SELECT USING (TRUE);

-- Strict owner-only RLS for subscriptions, payments, and usage
CREATE POLICY "Users read own subscriptions" ON public.user_subscriptions
    FOR SELECT USING (auth.uid()::text = user_id);
CREATE POLICY "Companies read own subscriptions" ON public.company_subscriptions
    FOR SELECT USING (auth.uid()::text = company_id);
CREATE POLICY "Subscribers read own payments" ON public.subscription_payments
    FOR SELECT USING (auth.uid()::text = subscriber_id);
CREATE POLICY "Subscribers read own usage" ON public.subscription_usage
    FOR SELECT USING (auth.uid()::text = subscriber_id);

-- Server-side expiry validation function
CREATE OR REPLACE FUNCTION public.expire_overdue_subscriptions()
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
BEGIN
    UPDATE public.user_subscriptions
    SET status = 'expired', updated_at = NOW()
    WHERE status = 'active' AND expires_at IS NOT NULL AND expires_at < NOW();

    UPDATE public.company_subscriptions
    SET status = 'expired', updated_at = NOW()
    WHERE status = 'active' AND expires_at IS NOT NULL AND expires_at < NOW();
END;
$$;

-- Seed default plans
INSERT INTO public.subscription_plans (id, code, name, target_role, badge, description, monthly_price_inr, yearly_price_inr, is_active, is_default, sort_order)
VALUES
    ('eco_free', 'eco_free', 'Eco Free', 'user', 'Default plan', 'Core waste scanning, Virtual Bin, doorstep pickups, cash payouts & Leaf Coins.', 0, 0, TRUE, TRUE, 1),
    ('eco_plus', 'eco_plus', 'Eco Plus', 'user', 'Optional premium', 'Advanced waste analytics, impact reports, premium DIY, coin multiplier & export.', 49, 490, TRUE, FALSE, 2),
    ('eco_family', 'eco_family', 'Eco Family', 'user', 'Family plan', 'Multiple household profiles, family dashboard, combined stats & monthly reports.', 99, 990, TRUE, FALSE, 3),
    ('buyer_starter', 'buyer_starter', 'Buyer Starter', 'company', 'Entry plan', 'Company registration, GST/KYC verification, limited stock browsing & orders.', 0, 0, TRUE, TRUE, 1),
    ('buyer_pro', 'buyer_pro', 'Buyer Pro', 'company', 'Recommended', 'Full godown stock feed, advanced filters, bulk pooling, manifests & ESG reports.', 1499, 14990, TRUE, FALSE, 2),
    ('enterprise_buyer', 'enterprise_buyer', 'Enterprise Buyer', 'company', 'Enterprise', 'Multi-branch access, employee seats, API integration, custom ESG & dedicated support.', 4999, 49990, TRUE, FALSE, 3)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.platform_commissions (id, bulk_order_commission_percent, subscriptions_enabled)
VALUES ('default', 5.00, TRUE)
ON CONFLICT (id) DO NOTHING;
