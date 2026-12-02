// Jung Tarot Edge Function: authenticated DeepSeek proxy with a free-reading quota.
//
// The DeepSeek API key lives only in Supabase secrets (DEEPSEEK_API_KEY) and is never
// shipped to the device. The app sends its Supabase user JWT; the function checks the
// user's plan, enforces the free quota, calls DeepSeek and records the reading.

const DEEPSEEK_URL = 'https://api.deepseek.com/chat/completions'
const MODEL = 'deepseek-flash'
const FREE_READINGS = 1

const CORS_HEADERS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, apikey, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
}

type Plan = 'subscriber' | 'free'

interface ReadingRequest {
  spreadType: string
  prompt: string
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

async function resolvePlan(userId: string): Promise<Plan> {
  const response = await fetch(
    `${env('SUPABASE_URL')}/rest/v1/entitlements?user_id=eq.${userId}&select=plan,expires_at`,
    {
      headers: {
        apikey: env('SUPABASE_SERVICE_ROLE_KEY'),
        Authorization: `Bearer ${env('SUPABASE_SERVICE_ROLE_KEY')}`,
      },
    },
  )
  if (!response.ok) throw new Error(`entitlements lookup failed: ${response.status}`)

  const rows = (await response.json()) as Array<{ plan: string; expires_at: string | null }>
  const row = rows[0]
  if (!row || row.plan !== 'subscriber') return 'free'
  if (row.expires_at && new Date(row.expires_at).getTime() < Date.now()) return 'free'
  return 'subscriber'
}

async function countReadings(userId: string): Promise<number> {
  const response = await fetch(
    `${env('SUPABASE_URL')}/rest/v1/readings?user_id=eq.${userId}&select=id`,
    {
      headers: {
        apikey: env('SUPABASE_SERVICE_ROLE_KEY'),
        Authorization: `Bearer ${env('SUPABASE_SERVICE_ROLE_KEY')}`,
        Prefer: 'count=exact',
        Range: '0-0',
      },
    },
  )
  if (!response.ok) throw new Error(`readings count failed: ${response.status}`)

  const contentRange = response.headers.get('content-range') ?? '*/0'
  const total = Number(contentRange.split('/')[1])
  return Number.isFinite(total) ? total : 0
}

async function recordReading(userId: string, spreadType: string): Promise<void> {
  const response = await fetch(`${env('SUPABASE_URL')}/rest/v1/readings`, {
    method: 'POST',
    headers: {
      apikey: env('SUPABASE_SERVICE_ROLE_KEY'),
      Authorization: `Bearer ${env('SUPABASE_SERVICE_ROLE_KEY')}`,
      'Content-Type': 'application/json',
      Prefer: 'return=minimal',
    },
    body: JSON.stringify({ user_id: userId, spread_type: spreadType }),
  })
  if (!response.ok) throw new Error(`reading insert failed: ${response.status}`)
}

async function callDeepSeek(prompt: string): Promise<string> {
  const response = await fetch(DEEPSEEK_URL, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${env('DEEPSEEK_API_KEY')}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      model: MODEL,
      messages: [{ role: 'user', content: prompt }],
      temperature: 0.9,
      max_tokens: 800,
      thinking: { type: 'disabled' },
    }),
  })

  if (!response.ok) {
    const detail = (await response.text()).slice(0, 300)
    throw new UpstreamError(response.status, detail)
  }

  const payload = await response.json()
  const content: unknown = payload?.choices?.[0]?.message?.content
  return typeof content === 'string' ? content.trim() : ''
}

class UpstreamError extends Error {
  constructor(readonly status: number, message: string) {
    super(message)
  }
}

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response(null, { status: 204, headers: CORS_HEADERS })
  if (req.method !== 'POST') return json({ error: 'method_not_allowed' }, 405)

  const authHeader = req.headers.get('Authorization') ?? ''
  const token = authHeader.replace(/^Bearer\s+/i, '')
  if (!token) return json({ error: 'unauthorized' }, 401)

  const userResponse = await fetch(`${env('SUPABASE_URL')}/auth/v1/user`, {
    headers: {
      apikey: env('SUPABASE_ANON_KEY'),
      Authorization: `Bearer ${token}`,
    },
  })
  if (!userResponse.ok) return json({ error: 'unauthorized' }, 401)

  const user = (await userResponse.json()) as { id: string }

  let request: ReadingRequest
  try {
    request = await req.json()
  } catch {
    return json({ error: 'invalid_json' }, 400)
  }
  if (typeof request.prompt !== 'string' || request.prompt.trim().length === 0) {
    return json({ error: 'missing_prompt' }, 400)
  }
  if (request.prompt.length > 4000) return json({ error: 'prompt_too_long' }, 400)
  const spreadType = typeof request.spreadType === 'string' ? request.spreadType : 'unknown'

  try {
    const plan = await resolvePlan(user.id)
    if (plan === 'free') {
      const used = await countReadings(user.id)
      if (used >= FREE_READINGS) {
        return json({ error: 'quota_exhausted', freeReadings: FREE_READINGS }, 402)
      }
    }

    const text = await callDeepSeek(request.prompt)
    if (!text) return json({ error: 'empty_response' }, 502)

    await recordReading(user.id, spreadType)
    return json({ text, plan })
  } catch (error) {
    if (error instanceof UpstreamError) {
      console.error('DeepSeek error', error.status, error.message)
      return json({ error: 'upstream_error', status: error.status }, 502)
    }
    console.error('generate-reading failed', error)
    return json({ error: 'internal_error' }, 500)
  }
})
