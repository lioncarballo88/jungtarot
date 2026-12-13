// Jung Tarot Edge Function: deletes the calling user's account.
//
// Google Play requires apps with accounts to offer in-app account deletion. The client
// sends its Supabase access token; the function validates it against Supabase Auth and
// then removes the auth user with the service role. profile, entitlements, readings,
// journal_entries and feedback rows disappear through ON DELETE CASCADE.
//
// Verify JWT must be off: the function validates the token itself so it can answer with
// a JSON 401 instead of an HTML error page.

const CORS_HEADERS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, apikey, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...CORS_HEADERS, 'Content-Type': 'application/json' },
  })
}

function env(name: string): string {
  const value = Deno.env.get(name)
  if (!value) throw new Error(`Missing environment variable: ${name}`)
  return value
}

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response(null, { status: 204, headers: CORS_HEADERS })
  if (req.method !== 'POST') return json({ error: 'method_not_allowed' }, 405)

  const token = (req.headers.get('Authorization') ?? '').replace(/^Bearer\s+/i, '')
  if (!token) return json({ error: 'unauthorized' }, 401)

  try {
    const userResponse = await fetch(`${env('SUPABASE_URL')}/auth/v1/user`, {
      headers: {
        apikey: env('SUPABASE_ANON_KEY'),
        Authorization: `Bearer ${token}`,
      },
    })
    if (!userResponse.ok) return json({ error: 'unauthorized' }, 401)

    const user = (await userResponse.json()) as { id: string }
    const serviceKey = env('SUPABASE_SERVICE_ROLE_KEY')

    const deleteResponse = await fetch(`${env('SUPABASE_URL')}/auth/v1/admin/users/${user.id}`, {
      method: 'DELETE',
      headers: {
        apikey: serviceKey,
        Authorization: `Bearer ${serviceKey}`,
      },
    })

    if (!deleteResponse.ok) {
      const detail = (await deleteResponse.text()).slice(0, 300)
      console.error('delete-account failed', deleteResponse.status, detail)
      return json({ error: 'delete_failed' }, 502)
    }

    return json({ deleted: true })
  } catch (error) {
    console.error('delete-account crashed', error)
    return json({ error: 'internal_error' }, 500)
  }
})
