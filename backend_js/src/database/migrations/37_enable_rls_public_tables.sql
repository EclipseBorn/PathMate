-- Migration 37: Enable Row Level Security (RLS) on all public schema tables
-- Resolves Supabase security lint: 0013_rls_disabled_in_public
--
-- Architecture note:
-- PathMate accesses PostgreSQL exclusively through the Node.js backend using
-- the `postgres` role (which has BYPASSRLS). Enabling RLS with explicit
-- deny-all policies for PostgREST roles (`anon`, `authenticated`) blocks
-- unauthorized direct Data API access while keeping backend operations intact.

DO $$
DECLARE
  tbl RECORD;
  policy_name CONSTANT text := 'deny_postgrest_public_access';
BEGIN
  FOR tbl IN
    SELECT tablename
    FROM pg_tables
    WHERE schemaname = 'public'
  LOOP
    EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY;', tbl.tablename);

    IF NOT EXISTS (
      SELECT 1
      FROM pg_policies
      WHERE schemaname = 'public'
        AND tablename = tbl.tablename
        AND policyname = policy_name
    ) THEN
      IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'anon')
         AND EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'authenticated') THEN
        EXECUTE format(
          'CREATE POLICY %I ON public.%I FOR ALL TO anon, authenticated USING (false) WITH CHECK (false);',
          policy_name,
          tbl.tablename
        );
      END IF;
    END IF;
  END LOOP;
END $$;
