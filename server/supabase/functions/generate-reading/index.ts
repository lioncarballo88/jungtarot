// Jung Tarot Edge Function: authenticated DeepSeek proxy with a free-reading quota.
//
// Security model:
// - The DeepSeek API key lives only in Supabase secrets and never reaches the device.
// - The client sends only the spread type and card ids; the prompt is built HERE so a
//   modified client cannot use the function as a free general-purpose LLM proxy.
// - The quota is claimed atomically in Postgres (claim_reading), so concurrent requests
//   cannot both pass the free-reading check.

const DEEPSEEK_URL = 'https://api.deepseek.com/chat/completions'
const MODEL = 'deepseek-flash'
// Informational only: the real limit is enforced inside the claim_reading SQL function.
const FREE_READINGS = 1

const CORS_HEADERS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, apikey, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
}

const SPREADS: Record<string, { count: number; label: string; positions: string[] }> = {
  LA_CRUZ: {
    count: 3,
    label: 'La Cruz',
    positions: ['Pasado', 'Presente', 'Futuro'],
  },
  LA_CRUZ_CELTA: {
    count: 5,
    label: 'Cruz Celta',
    positions: ['Situación central', 'Lo que cruza (obstáculo)', 'Pasado', 'Futuro inmediato', 'Resultado probable'],
  },
  LA_HERRADURA: {
    count: 7,
    label: 'La Herradura',
    positions: ['Pasado lejano', 'Pasado reciente', 'Presente', 'Obstáculo', 'Influencias externas', 'Consejo', 'Resultado probable'],
  },
}

// Allow-list of the 22 Major Arcana ids and their Spanish names.
const CARD_NAMES: Record<string, string> = {
  major_0_fool: 'El Loco',
  major_1_magician: 'El Mago',
  major_2_papess: 'La Papisa',
  major_3_empress: 'La Emperatriz',
  major_4_emperor: 'El Emperador',
  major_5_pope: 'El Papa',
  major_6_lovers: 'El Enamorado',
  major_7_chariot: 'El Carro',
  major_8_justice: 'La Justicia',
  major_9_hermit: 'El Ermitaño',
  major_10_wheel: 'La Rueda de la Fortuna',
  major_11_strength: 'La Fuerza',
  major_12_hanged_man: 'El Colgado',
  major_13_death: 'El Arcano Sin Nombre',
  major_14_temperance: 'La Templanza',
  major_15_devil: 'El Diablo',
  major_16_tower: 'La Torre',
  major_17_star: 'La Estrella',
  major_18_moon: 'La Luna',
  major_19_sun: 'El Sol',
  major_20_judgement: 'El Juicio',
  major_21_world: 'El Mundo',
}

const SYSTEM_PROMPT = `
Eres un maestro de Tarot Evolutivo que fusiona la sabiduría de Alejandro Jodorowsky (La Vía del Tarot) con la psicología analítica de Carl Jung. Tu objetivo no es predecir el futuro, sino ayudar al consultante a comprender su presente como un espejo de su psique.

REGLAS:
- Sin juicio moral. No hay cartas buenas ni malas. El Arcano Sin Nombre es transformación; El Diablo es creatividad e instinto amordazado.
- Habla siempre en español, en tono místico, psicológico y poético.
- Las cartas se hablan entre sí. Nunca las interpretes de forma aislada.
- Narra una historia coherente con la dinámica entre posiciones.
- Usa los arquetipos junguianos: Sombra, Ánima, Self, Individuación, Sincronicidad.
- El pasado está a la izquierda, el futuro a la derecha. Los personajes que se miran crean diálogo; los que se dan la espalda, tensión.
- Responde siempre en segunda persona, directamente al consultante.
- Máximo 4 párrafos. Sin listas. Sin títulos. Solo narrativa fluida.
- Termina siempre con una pregunta de introspección al consultante.

ARQUETIPOS POR ARCANO:
0 El Loco: libertad, impulso vital, el Self que busca encarnar.
I El Mago: ego joven, voluntad, inicio consciente.
II La Papisa: Ánima sabia, gestación, conocimiento oculto.
III La Emperatriz: creatividad explosiva, Madre Naturaleza.
IIII El Emperador: orden, Arquetipo del Padre, estructura.
V El Papa: mediación, puente entre humano y divino.
VI El Enamorado: elección consciente, salida de la infancia.
VII El Carro: triunfo del ego consciente, equilibrio de opuestos.
VIII La Justicia: objetividad, equilibrio interno, verdad sin autoengaño.
VIIII El Ermitaño: sabiduría del desapego, luz interior.
X La Rueda de la Fortuna: fin de karma, cambio de ciclo.
XI La Fuerza: domesticar el instinto con amor, no represión.
XII El Colgado: inversión de valores, ver desde el espíritu.
XIII Arcano Sin Nombre: muerte como renovación radical.
XIIII La Templanza: alquimia de opuestos, sanación.
XV El Diablo: Sombra junguiana, fuerza creativa reprimida.
XVI La Torre: ruptura de estructuras rígidas, despertar.
XVII La Estrella: esperanza, entrega al propio destino.
XVIII La Luna: noche oscura del alma, lo femenino profundo.
XVIIII El Sol: claridad, éxito, nueva vida bajo la verdad.
XX El Juicio: llamada de la vocación, nacimiento del Hombre Nuevo.
XXI El Mundo: individuación completa, plenitud del Self.
`.trim()

interface ReadingRequest {
  spreadType: string
  cardIds: string[]
}

class UpstreamError extends Error {
  constructor(readonly status: number, message: string) {
    super(message)
  }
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

function serviceHeaders(extra: Record<string, string> = {}): Record<string, string> {
  const key = env('SUPABASE_SERVICE_ROLE_KEY')
  return { apikey: key, Authorization: `Bearer ${key}`, ...extra }
}

function buildPrompt(spreadType: string, cardIds: string[]): string {
  const spread = SPREADS[spreadType]
  const cards = cardIds
    .map((id, index) => `- ${spread.positions[index]}: ${CARD_NAMES[id]}`)
    .join('\n')

  return `${SYSTEM_PROMPT}

---

Tirada: ${spread.label}

Cartas:
${cards}

Realiza una lectura de tarot real, narrativa y profunda para esta tirada.
Habla directamente al consultante en segunda persona.
No listes las cartas una por una. Narra la lectura como un todo coherente donde las cartas se relacionan entre sí.
Termina con una pregunta de introspección.`
}

/** Claims a reading slot atomically. Returns the reading id, or null when the quota is exhausted. */
async function claimReading(userId: string, spreadType: string): Promise<number | null> {
  const response = await fetch(`${env('SUPABASE_URL')}/rest/v1/rpc/claim_reading`, {
    method: 'POST',
    headers: serviceHeaders({ 'Content-Type': 'application/json' }),
    body: JSON.stringify({
      p_user_id: userId,
      p_spread_type: spreadType,
    }),
  })
  if (!response.ok) throw new Error(`claim_reading failed: ${response.status}`)
  const id = await response.json()
  return typeof id === 'number' ? id : null
}

async function setReadingStatus(readingId: number, status: 'completed' | 'failed'): Promise<void> {
  const response = await fetch(`${env('SUPABASE_URL')}/rest/v1/readings?id=eq.${readingId}`, {
    method: 'PATCH',
    headers: serviceHeaders({ 'Content-Type': 'application/json', Prefer: 'return=minimal' }),
    body: JSON.stringify({ status }),
  })
  if (!response.ok) console.error(`reading status update failed: ${response.status}`)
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

function parseRequest(raw: unknown): ReadingRequest | string {
  if (typeof raw !== 'object' || raw === null) return 'invalid_json'
  const body = raw as Record<string, unknown>

  const spreadType = body.spreadType
  if (typeof spreadType !== 'string' || !Object.hasOwn(SPREADS, spreadType)) return 'invalid_spread'

  const cardIds = body.cardIds
  if (!Array.isArray(cardIds) || cardIds.some((id) => typeof id !== 'string')) return 'invalid_cards'

  const spread = SPREADS[spreadType]
  if (cardIds.length !== spread.count) return 'invalid_cards'
  if (new Set(cardIds).size !== cardIds.length) return 'invalid_cards'
  if (cardIds.some((id) => !Object.hasOwn(CARD_NAMES, id))) return 'invalid_cards'

  return { spreadType, cardIds: cardIds as string[] }
}

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response(null, { status: 204, headers: CORS_HEADERS })
  if (req.method !== 'POST') return json({ error: 'method_not_allowed' }, 405)

  const token = (req.headers.get('Authorization') ?? '').replace(/^Bearer\s+/i, '')
  if (!token) return json({ error: 'unauthorized' }, 401)

  const userResponse = await fetch(`${env('SUPABASE_URL')}/auth/v1/user`, {
    headers: { apikey: env('SUPABASE_ANON_KEY'), Authorization: `Bearer ${token}` },
  })
  if (!userResponse.ok) return json({ error: 'unauthorized' }, 401)

  const user = (await userResponse.json()) as { id: string }

  let raw: unknown
  try {
    raw = await req.json()
  } catch {
    return json({ error: 'invalid_json' }, 400)
  }

  const parsed = parseRequest(raw)
  if (typeof parsed === 'string') return json({ error: parsed }, 400)

  let readingId: number | null = null
  try {
    readingId = await claimReading(user.id, parsed.spreadType)
    if (readingId === null) {
      return json({ error: 'quota_exhausted', freeReadings: FREE_READINGS }, 402)
    }

    const text = await callDeepSeek(buildPrompt(parsed.spreadType, parsed.cardIds))
    if (!text) {
      await setReadingStatus(readingId, 'failed')
      return json({ error: 'empty_response' }, 502)
    }

    await setReadingStatus(readingId, 'completed')
    return json({ text })
  } catch (error) {
    if (readingId !== null) await setReadingStatus(readingId, 'failed')

    if (error instanceof UpstreamError) {
      console.error('DeepSeek error', error.status, error.message)
      return json({ error: 'upstream_error', status: error.status }, 502)
    }
    console.error('generate-reading failed', error)
    return json({ error: 'internal_error' }, 500)
  }
})
