# Jung Tarot backend

The app never talks to DeepSeek directly. It calls a Supabase Edge Function that:

1. Validates the user's Supabase JWT.
2. Checks the user's plan (`free` / `subscriber`) and the free-reading quota.
3. Calls DeepSeek with the key stored **only** in Supabase secrets.
4. Records the reading so the quota can be enforced.

```
App Android ──► Supabase Edge Function (generate-reading)
                  ├── Auth: valida JWT del usuario
                  ├── Cuota: 1 lectura gratis, ilimitadas para suscriptores
                  └── DeepSeek API (la key vive solo aquí)
```

Everything in this folder is deployable as-is; the only manual step is creating the Supabase project and pasting two values.

---

## 1. Create the Supabase project

1. Go to [database.new](https://database.new/) and create a project (the free tier is enough to start).
2. Copy the **project ref** (the `xxxxx` in `https://xxxxx.supabase.co`) and your keys from **Settings → API keys**:
   - **Publishable / anon key** — goes in the app.
   - **Secret / service_role key** — used only by the function, never in the app.

## 2. Create the tables

Open **SQL Editor → New query**, paste the contents of
[`supabase/migrations/20261202000000_usage_and_entitlements.sql`](supabase/migrations/20261202000000_usage_and_entitlements.sql)
and run it.

This creates `profiles`, `entitlements` and `readings` with Row Level Security so each user can only read their own rows. Writes happen only through the function.

## 3. Store the DeepSeek key as a secret

**Dashboard → Edge Functions → Secrets** → add:

| Key | Value |
|---|---|
| `DEEPSEEK_API_KEY` | `sk-...` (your DeepSeek key) |

`SUPABASE_URL`, `SUPABASE_ANON_KEY` and `SUPABASE_SERVICE_ROLE_KEY` are injected automatically by Supabase.

> ⚠️ Once the function is live, **revoke the old key** if it was ever shipped inside an APK.

## 4. Deploy the function

### Option A — Dashboard (fastest, no tools)

1. **Edge Functions → Deploy a new function → Via Editor**.
2. Name it `generate-reading`.
3. Paste the contents of [`supabase/functions/generate-reading/index.ts`](supabase/functions/generate-reading/index.ts).
4. **Deploy**.
5. In the function settings, turn **Verify JWT off** (the function validates the user itself so it can return a proper `401` JSON body).

### Option B — CLI

```bash
npm install -g supabase
supabase login
supabase link --project-ref YOUR_PROJECT_REF
supabase functions deploy generate-reading --no-verify-jwt
```

## 5. Test it

Calls require a user JWT. Get a test user's token first (create one in **Authentication → Users → Add user**, or sign in from the app once auth is wired).

```bash
curl -X POST "https://YOUR_PROJECT_REF.supabase.co/functions/v1/generate-reading" \
  -H "Authorization: Bearer USER_ACCESS_TOKEN" \
  -H "apikey: YOUR_ANON_KEY" \
  -H "Content-Type: application/json" \
  -d '{"spreadType":"LA_CRUZ","prompt":"Responde solo: OK"}'
```

Expected: `{"text":"OK","plan":"free"}` the first time, then `{"error":"quota_exhausted"}` (HTTP 402).

## 6. Point the app at the backend

In the project root `local.properties`:

```properties
backend.url=https://YOUR_PROJECT_REF.supabase.co/functions/v1/generate-reading
supabase.anon.key=YOUR_ANON_KEY
```

Then rebuild: `./gradlew assembleDebug`.

## 7. Manage subscriptions (until Play Billing is wired)

The function treats a user as `subscriber` when their `entitlements` row has `plan = 'subscriber'` and `expires_at` is null or in the future.

**Grant a subscription** (SQL Editor):

```sql
insert into public.entitlements (user_id, plan, source, expires_at)
values ('USER_UUID', 'subscriber', 'manual', now() + interval '1 month')
on conflict (user_id) do update
  set plan = excluded.plan, source = excluded.source,
      expires_at = excluded.expires_at, updated_at = now();
```

**Revoke it:**

```sql
update public.entitlements set plan = 'free', expires_at = null where user_id = 'USER_UUID';
```

**See a user's usage:**

```sql
select u.email, count(r.id) as readings
from auth.users u
left join public.readings r on r.user_id = u.id
group by u.email order by readings desc;
```

When Play Billing is added, a new function (e.g. `play-webhook`) will verify the purchase server-side and write the same `entitlements` row — the quota logic does not change.

## 8. Auth (next step)

The app currently sends an empty token, so the backend responds `401` and the UI shows "Tu sesión expiró". To enable real usage:

1. **Google Cloud Console** → create an **Android** OAuth client with your app's package name and SHA‑1 (debug and release keystores differ — add both).
2. **Supabase → Authentication → Providers → Google** → enable and paste the client ID.
3. In the app, sign in with the Google ID token and send the resulting Supabase access token to `HomeViewModel.runReading(accessToken)`.

## Files

| Path | Purpose |
|---|---|
| `supabase/functions/generate-reading/index.ts` | Auth check, quota, DeepSeek proxy, usage recording |
| `supabase/migrations/20261202000000_usage_and_entitlements.sql` | Tables, trigger and RLS policies |
| `supabase/config.toml` | Function config (`verify_jwt = false`) |
| `.env.example` | Local secrets template for `supabase functions serve` |
