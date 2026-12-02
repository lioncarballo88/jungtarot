-- Jung Tarot: usage quota + entitlements
-- Run this in Supabase SQL Editor (Dashboard > SQL Editor > New query).
-- Safe to run again on an existing project: it upgrades the schema in place.

create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    email text,
    created_at timestamptz not null default now()
);

create table if not exists public.entitlements (
    user_id uuid primary key references auth.users (id) on delete cascade,
    plan text not null default 'free' check (plan in ('free', 'subscriber')),
    -- 'google_play' until Play Billing verification is wired up
    source text not null default 'manual',
    expires_at timestamptz,
    updated_at timestamptz not null default now()
);

create table if not exists public.readings (
    id bigint generated always as identity primary key,
    user_id uuid not null references auth.users (id) on delete cascade,
    spread_type text not null,
    created_at timestamptz not null default now()
);

-- pending: claimed before the AI call; completed: AI answered; failed: AI failed
alter table public.readings
    add column if not exists status text not null default 'completed';

alter table public.readings
    drop constraint if exists readings_status_check;
alter table public.readings
    add constraint readings_status_check check (status in ('pending', 'completed', 'failed'));

create index if not exists readings_user_created_idx on public.readings (user_id, created_at desc);

-- Keep a profile row in sync with auth.users
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    insert into public.profiles (id, email)
    values (new.id, new.email)
    on conflict (id) do update set email = excluded.email;
    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert or update of email on auth.users
    for each row execute function public.handle_new_user();

-- Atomically claim a reading slot.
-- Serializes concurrent requests per user by locking the entitlements row, so two
-- simultaneous requests can never both pass the quota check.
-- The free limit is a constant here on purpose: callers must not be able to raise it.
-- Returns the new reading id, or NULL when the free quota is exhausted.
create or replace function public.claim_reading(
    p_user_id uuid,
    p_spread_type text
)
returns bigint
language plpgsql
security definer
set search_path = public
as $$
declare
    v_free_limit constant int := 1;
    v_plan text;
    v_expires timestamptz;
    v_used int;
    v_id bigint;
begin
    -- Ensure a row exists so we always have something to lock.
    insert into public.entitlements (user_id) values (p_user_id)
    on conflict (user_id) do nothing;

    select plan, expires_at into v_plan, v_expires
    from public.entitlements where user_id = p_user_id
    for update;

    if v_plan is distinct from 'subscriber' or (v_expires is not null and v_expires < now()) then
        select count(*) into v_used
        from public.readings
        where user_id = p_user_id and status <> 'failed';

        if v_used >= v_free_limit then
            return null;
        end if;
    end if;

    insert into public.readings (user_id, spread_type, status)
    values (p_user_id, p_spread_type, 'pending')
    returning id into v_id;

    return v_id;
end;
$$;

-- Only the backend (service role) may claim readings. Without this, any authenticated
-- user could call the RPC with someone else's id and burn their free quota.
revoke all on function public.claim_reading(uuid, text) from public;
revoke all on function public.claim_reading(uuid, text) from anon;
revoke all on function public.claim_reading(uuid, text) from authenticated;
grant execute on function public.claim_reading(uuid, text) to service_role;

-- handle_new_user is trigger-only; keep it off the public API surface as well.
revoke all on function public.handle_new_user() from public;
revoke all on function public.handle_new_user() from anon;
revoke all on function public.handle_new_user() from authenticated;

alter table public.profiles enable row level security;
alter table public.entitlements enable row level security;
alter table public.readings enable row level security;

drop policy if exists "profiles_select_own" on public.profiles;
create policy "profiles_select_own" on public.profiles
    for select using (auth.uid() = id);

drop policy if exists "entitlements_select_own" on public.entitlements;
create policy "entitlements_select_own" on public.entitlements
    for select using (auth.uid() = user_id);

drop policy if exists "readings_select_own" on public.readings;
create policy "readings_select_own" on public.readings
    for select using (auth.uid() = user_id);

-- Writes to entitlements and readings only happen through the Edge Function
-- (service role) or the claim_reading function, so no insert/update policies
-- are defined on purpose.
