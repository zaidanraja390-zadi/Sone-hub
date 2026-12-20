-- Tailor Shop — Complete Supabase Setup SQL
-- Run this once in your Supabase Dashboard -> SQL Editor -> New query.
-- Safe to re-run; uses IF NOT EXISTS and DROP POLICY IF EXISTS.

-- 1. Owner / Studio Profiles (linked directly to Supabase Auth users)
CREATE TABLE IF NOT EXISTS public.profiles (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  name TEXT NOT NULL DEFAULT '',
  shop_name TEXT NOT NULL DEFAULT 'Tailor Shop',
  email TEXT NOT NULL DEFAULT '',
  phone TEXT NOT NULL DEFAULT '',
  whatsapp TEXT NOT NULL DEFAULT '',
  address TEXT NOT NULL DEFAULT '',
  bio TEXT NOT NULL DEFAULT '',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Shared Designs Catalog (visible to all users, editable only by owner)
CREATE TABLE IF NOT EXISTS public.tailor_designs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  title TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  category TEXT NOT NULL DEFAULT 'Custom',
  price NUMERIC(10, 2) NOT NULL DEFAULT 0 CHECK (price >= 0),
  turnaround_days INTEGER NOT NULL DEFAULT 7 CHECK (turnaround_days >= 1),
  turnaround_label TEXT NOT NULL DEFAULT '7 days',
  photo_urls TEXT[] NOT NULL DEFAULT '{}',
  is_available BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Customer Orders & Requests (public insert, owner-only read/update/delete)
CREATE TABLE IF NOT EXISTS public.tailor_orders (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  order_code TEXT NOT NULL UNIQUE,
  owner_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  design_id UUID REFERENCES public.tailor_designs(id) ON DELETE SET NULL,
  design_title TEXT NOT NULL,
  customer_name TEXT NOT NULL,
  customer_phone TEXT NOT NULL,
  customer_email TEXT NOT NULL DEFAULT '',
  measurements TEXT NOT NULL DEFAULT '',
  fabric_notes TEXT NOT NULL DEFAULT '',
  preferred_date TEXT NOT NULL DEFAULT '',
  quoted_price NUMERIC(10, 2) CHECK (quoted_price IS NULL OR quoted_price >= 0),
  status TEXT NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending', 'accepted', 'in_progress', 'ready', 'completed', 'rejected')),
  owner_note TEXT NOT NULL DEFAULT '',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_tailor_designs_category ON public.tailor_designs(category);
CREATE INDEX IF NOT EXISTS idx_tailor_designs_price ON public.tailor_designs(price);
CREATE INDEX IF NOT EXISTS idx_tailor_designs_owner ON public.tailor_designs(owner_id);
CREATE INDEX IF NOT EXISTS idx_tailor_orders_owner_status ON public.tailor_orders(owner_id, status);
CREATE INDEX IF NOT EXISTS idx_tailor_orders_phone ON public.tailor_orders(customer_phone);
CREATE INDEX IF NOT EXISTS idx_tailor_orders_email ON public.tailor_orders(customer_email);

-- 4. Automatically keep updated_at fresh
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
  NEW.updated_at = NOW();
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_profiles_updated_at ON public.profiles;
CREATE TRIGGER trg_profiles_updated_at
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

DROP TRIGGER IF EXISTS trg_designs_updated_at ON public.tailor_designs;
CREATE TRIGGER trg_designs_updated_at
  BEFORE UPDATE ON public.tailor_designs
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

DROP TRIGGER IF EXISTS trg_orders_updated_at ON public.tailor_orders;
CREATE TRIGGER trg_orders_updated_at
  BEFORE UPDATE ON public.tailor_orders
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- 5. Safe automatic order code generator & default status on insert
CREATE OR REPLACE FUNCTION public.prepare_tailor_order()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
  IF NEW.order_code IS NULL OR btrim(NEW.order_code) = '' THEN
    NEW.order_code = 'TS-' || upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 6));
  END IF;
  -- Enforce pending initial status on unauthenticated public inserts
  IF auth.uid() IS NULL THEN
    NEW.status = 'pending';
    NEW.owner_note = '';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_prepare_tailor_order ON public.tailor_orders;
CREATE TRIGGER trg_prepare_tailor_order
  BEFORE INSERT ON public.tailor_orders
  FOR EACH ROW EXECUTE FUNCTION public.prepare_tailor_order();

-- 6. Row Level Security (RLS)
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tailor_designs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tailor_orders ENABLE ROW LEVEL SECURITY;

-- Profiles: public can view shop contact details, only owner can insert/update own profile
DROP POLICY IF EXISTS "Public can view shop profiles" ON public.profiles;
CREATE POLICY "Public can view shop profiles"
  ON public.profiles FOR SELECT
  USING (true);

DROP POLICY IF EXISTS "Owner can insert own profile" ON public.profiles;
CREATE POLICY "Owner can insert own profile"
  ON public.profiles FOR INSERT
  TO authenticated
  WITH CHECK (auth.uid() = id);

DROP POLICY IF EXISTS "Owner can update own profile" ON public.profiles;
CREATE POLICY "Owner can update own profile"
  ON public.profiles FOR UPDATE
  TO authenticated
  USING (auth.uid() = id)
  WITH CHECK (auth.uid() = id);

-- Designs: everyone can read available designs, only owner can create/edit/delete
DROP POLICY IF EXISTS "Everyone can view available designs" ON public.tailor_designs;
CREATE POLICY "Everyone can view available designs"
  ON public.tailor_designs FOR SELECT
  USING (is_available = true OR auth.uid() = owner_id);

DROP POLICY IF EXISTS "Owner can insert designs" ON public.tailor_designs;
CREATE POLICY "Owner can insert designs"
  ON public.tailor_designs FOR INSERT
  TO authenticated
  WITH CHECK (auth.uid() = owner_id);

DROP POLICY IF EXISTS "Owner can update own designs" ON public.tailor_designs;
CREATE POLICY "Owner can update own designs"
  ON public.tailor_designs FOR UPDATE
  TO authenticated
  USING (auth.uid() = owner_id)
  WITH CHECK (auth.uid() = owner_id);

DROP POLICY IF EXISTS "Owner can delete own designs" ON public.tailor_designs;
CREATE POLICY "Owner can delete own designs"
  ON public.tailor_designs FOR DELETE
  TO authenticated
  USING (auth.uid() = owner_id);

-- Orders: anyone can submit an order request; only the owner can view/update/delete orders
DROP POLICY IF EXISTS "Anyone can submit order requests" ON public.tailor_orders;
CREATE POLICY "Anyone can submit order requests"
  ON public.tailor_orders FOR INSERT
  TO anon, authenticated
  WITH CHECK (
    btrim(customer_name) <> ''
    AND btrim(customer_phone) <> ''
    AND status = 'pending'
  );

DROP POLICY IF EXISTS "Owner can view own orders" ON public.tailor_orders;
CREATE POLICY "Owner can view own orders"
  ON public.tailor_orders FOR SELECT
  TO authenticated
  USING (auth.uid() = owner_id);

DROP POLICY IF EXISTS "Owner can update own orders" ON public.tailor_orders;
CREATE POLICY "Owner can update own orders"
  ON public.tailor_orders FOR UPDATE
  TO authenticated
  USING (auth.uid() = owner_id)
  WITH CHECK (auth.uid() = owner_id);

DROP POLICY IF EXISTS "Owner can delete own orders" ON public.tailor_orders;
CREATE POLICY "Owner can delete own orders"
  ON public.tailor_orders FOR DELETE
  TO authenticated
  USING (auth.uid() = owner_id);

-- 7. Safe Customer Order Lookup RPC (matches exact phone, email, or order code)
-- Redacts phone/email in the response so customers only see status & tailor notes.
CREATE OR REPLACE FUNCTION public.lookup_tailor_orders(p_contact TEXT)
RETURNS TABLE (
  id UUID,
  order_code TEXT,
  owner_id UUID,
  design_id UUID,
  design_title TEXT,
  customer_name TEXT,
  measurements TEXT,
  fabric_notes TEXT,
  preferred_date TEXT,
  quoted_price NUMERIC(10, 2),
  status TEXT,
  owner_note TEXT,
  created_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ
)
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT
    o.id,
    o.order_code,
    o.owner_id,
    o.design_id,
    o.design_title,
    o.customer_name,
    o.measurements,
    o.fabric_notes,
    o.preferred_date,
    o.quoted_price,
    o.status,
    o.owner_note,
    o.created_at,
    o.updated_at
  FROM public.tailor_orders o
  WHERE length(btrim(coalesce(p_contact, ''))) >= 4
    AND (
      lower(o.customer_email) = lower(btrim(p_contact))
      OR lower(o.customer_phone) = lower(btrim(p_contact))
      OR upper(o.order_code) = upper(btrim(p_contact))
    )
  ORDER BY o.created_at DESC
  LIMIT 30;
$$;

GRANT EXECUTE ON FUNCTION public.lookup_tailor_orders(TEXT) TO anon, authenticated;

-- 8. Storage bucket for design photos (public read, authenticated owner-folder upload/delete)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'design-photos',
  'design-photos',
  true,
  8388608,
  ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS "Public can view design photos" ON storage.objects;
CREATE POLICY "Public can view design photos"
  ON storage.objects FOR SELECT
  USING (bucket_id = 'design-photos');

DROP POLICY IF EXISTS "Authenticated users can upload own design photos" ON storage.objects;
CREATE POLICY "Authenticated users can upload own design photos"
  ON storage.objects FOR INSERT
  TO authenticated
  WITH CHECK (
    bucket_id = 'design-photos'
    AND (storage.foldername(name))[1] = auth.uid()::text
  );

DROP POLICY IF EXISTS "Authenticated users can delete own design photos" ON storage.objects;
CREATE POLICY "Authenticated users can delete own design photos"
  ON storage.objects FOR DELETE
  TO authenticated
  USING (
    bucket_id = 'design-photos'
    AND (storage.foldername(name))[1] = auth.uid()::text
  );
