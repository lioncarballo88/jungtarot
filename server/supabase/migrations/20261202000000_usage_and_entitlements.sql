-- Jung Tarot: usage quota + entitlements
-- Run this in Supabase SQL Editor (Dashboard > SQL Editor > New query)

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
-- (service role), so no insert/update policies are defined on purpose.
