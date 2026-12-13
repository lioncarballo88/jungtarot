# Jung Tarot backend

The app never talks to DeepSeek directly. It calls a Supabase Edge Function that:

1. Validates the user's Supabase JWT.
2. Builds the prompt **server-side** from the spread type and card ids, so a modified
   client cannot use the function as a general-purpose LLM proxy.
3. Atomically claims a reading slot (`claim_reading` RPC), enforcing the free quota even
   under concurrent requests.
4. Calls DeepSeek with the key stored **only** in Supabase secrets.
5. Marks the reading `completed` (or `failed`, which does not consume quota).

```
App Android ──► Supabase Edge Function (generate-reading)
                  ├── Auth: valida JWT del usuario
                  ├── Prompt: se construye en el servidor (solo spreadType + cardIds)
                  ├── Cuota: claim_reading atómico (1 gratis, ilimitadas para suscriptores)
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

This creates `profiles`, `entitlements` and `readings` with Row Level Security so each user can only read their own rows, plus the `claim_reading` function that serializes quota checks per user. Writes happen only through the function.

> Safe to re-run on an existing project: it upgrades the schema in place (adds `readings.status` and `claim_reading`).

Then paste and run
[`supabase/migrations/20261204000000_articles.sql`](supabase/migrations/20261204000000_articles.sql).

This creates the public `articles` table for the in-app blog: RLS allows anyone (anon or
signed-in) to read only `published = true` rows, and writes happen only from the SQL editor
or with the service role. It also seeds the eight initial articles, so it is safe to re-run
(`on conflict (slug) do nothing`).

> The blog is public: the app reads it with the anon key alone, so it works even on the
> login screen without a session.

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
  -d '{"spreadType":"LA_CRUZ","cardIds":["major_17_star","major_19_sun","major_18_moon"]}'
```

Expected: `{"text":"..."}` the first time, then `{"error":"quota_exhausted"}` (HTTP 402).
Invalid spreads or card ids return `400` (`invalid_spread` / `invalid_cards`).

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

## 8. Auth

The app signs in with Google (Credential Manager) and sends the Supabase access token to the
backend. The session is stored encrypted on the device and refreshed on startup.

Setup:

1. **Google Cloud Console → Google Auth Platform → Clients** → create:
   - **Android** client: package `com.jungtarot.app` + the SHA‑1 of your keystore
     (debug and release keystores differ — add both).
   - **Web application** client with redirect URI
     `https://YOUR_PROJECT_REF.supabase.co/auth/v1/callback`.
2. **Supabase → Authentication → Providers → Google** → enable, paste the **Web** client ID and secret.
3. Put the **Web** client ID in `local.properties` as `google.web.client.id`.
4. Add your Google account under **Audience → Test users** while the app is unverified.

## 9. Eliminar cuenta (requisito de Google Play)

`supabase/functions/delete-account` borra la cuenta del usuario que llama. La función valida el
JWT contra Supabase Auth y elimina el usuario de `auth.users` con el service role; las filas de
`profiles`, `entitlements`, `readings`, `journal_entries` y `feedback` caen por `on delete cascade`.

Despliegue (igual que `generate-reading`, con **Verify JWT off**):

- **Dashboard:** *Edge Functions → Deploy a new function → Via Editor*, nombre `delete-account`,
  pega `supabase/functions/delete-account/index.ts` y despliega.
- **CLI:** `supabase functions deploy delete-account --no-verify-jwt`

### Pendientes del dueño en Google Play Console

Son formularios de consola, no código:

- **Formulario de seguridad de datos:** declarar cuenta de Google (nombre y correo), lecturas,
  bitácora y feedback.
- **Cuestionario de clasificación de contenido.**
- **URL pública del Aviso de Privacidad.**
- **URL web de eliminación de cuenta/datos** (obligatoria además del borrado in-app).

## Files

| Path | Purpose |
|---|---|
| `supabase/functions/generate-reading/index.ts` | Auth check, quota, DeepSeek proxy, usage recording |
| `supabase/functions/delete-account/index.ts` | Validates the JWT and deletes the auth user (Play requirement) |
| `supabase/migrations/20261202000000_usage_and_entitlements.sql` | Tables, trigger and RLS policies |
| `supabase/migrations/20261204000000_articles.sql` | Public `articles` table for the blog (RLS + seed) |
| `supabase/config.toml` | Function config (`verify_jwt = false`) |
| `.env.example` | Local secrets template for `supabase functions serve` |
