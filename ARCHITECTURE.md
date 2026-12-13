# Architecture

Jung Tarot follows **MVVM (Model-View-ViewModel)** with a clean separation into three layers: `data`, `domain`, and `ui`.

---

## Layer Overview

```
┌─────────────────────────────────────┐
│              UI Layer               │
│  HomeScreen / ResultScreen          │
│  Observes StateFlow from ViewModel  │
└────────────────┬────────────────────┘
                 │ observes
┌────────────────▼────────────────────┐
│           ViewModel Layer           │
│  HomeViewModel                      │
│  Holds UI state + triggers domain   │
└────────────────┬────────────────────┘
                 │ calls
┌────────────────▼────────────────────┐
│           Domain Layer              │
│  ReadingEngine → ReadingApiService │
│  Validates input, calls AI API      │
└────────────────┬────────────────────┘
                 │ reads
┌────────────────▼────────────────────┐
│            Data Layer               │
│  TarotRepository                    │
│  Static card catalog + metadata     │
└─────────────────────────────────────┘
```

---

## Data Layer

**`TarotRepository`** holds the complete 22-card Major Arcana catalog. Each card has:
- A unique `id` used as the canonical key throughout the app
- A French name (Tarot de Marseille original)
- A Spanish name map used exclusively inside AI-generated readings

**`TarotCard`** and **`CardMetadata`** are pure data classes with no dependencies.

**`SpreadType`** is an enum that owns its own display logic (`displayName()`, `description()`, `cardCount`), keeping spread-related logic co-located.

---

## Domain Layer

**`ReadingEngine`** is the single entry point for generating a reading. It:
1. Validates that the number of selected cards matches the spread
2. Resolves card IDs to full `CardMetadata` objects
3. Delegates to `ReadingApiService` for AI generation

**`ReadingApiService`** calls the Jung Tarot backend (a Supabase Edge Function) over HTTP with OkHttp. Key decisions:
- The DeepSeek key lives **only** in Supabase secrets — it is never shipped in the APK
- The request carries the user's Supabase JWT so the backend can enforce the free-reading quota and subscription plan
- The prompt (interpretive framework + card positions in Spanish) is built client-side and sent as plain text
- Retry logic with exponential backoff (2s, 4s, 8s) handles transient network failures and 5xx errors; `401` and `402` are not retried
- Errors are mapped to user-facing Spanish strings — the service never throws

**`ReadingModels`** contains only plain data classes (`ReadingRequest`, `TarotReading`, `ReadingError`). No logic lives here.

---

## Backend

`server/` holds the Supabase Edge Function `generate-reading` and the SQL migration:
1. Validates the user JWT against Supabase Auth
2. Looks up the `entitlements` row (`free` / `subscriber`) and counts `readings`
3. Rejects free users past their quota with `402`
4. Calls DeepSeek and records the reading

See [server/README.md](server/README.md) for setup.

---

## ViewModel Layer

**`HomeViewModel`** owns a single `TarotRepository` instance shared with `ReadingEngine` and `ReadingApiService` — no duplicate instantiation.

State is split into two `StateFlow`s intentionally:
- `state: StateFlow<HomeUiState>` — transient UI state (selected cards, loading, one-shot events)
- `currentReading: StateFlow<TarotReading?>` — persists the last reading independently of navigation events

`HomeEvent` is a sealed class used as a one-shot signal. `ReadingReady` carries no data — the reading lives in `currentReading`. This prevents the common bug where navigating to the result screen after the event is consumed results in a blank screen.

---

## UI Layer

**`HomeScreen`** is stateless — it receives all state and callbacks as parameters. Dialog state (`deckDialog`) is the only local `remember` state, which is appropriate since it's purely UI-local.

**`ResultScreen`** reads directly from `currentReading` StateFlow, not from the navigation event. This means the screen survives configuration changes and back-stack restoration correctly.

**Secondary screens** (`more`, `about`, `privacy`, `licenses`) are stateless composables that share `ScreenTopBar` for the back arrow. Their copy lives in `ui/legal/LegalText.kt`, so the disclaimer is written once and reused by the result screen and About.

**Theme.** Every visual token lives in `TarotPalette` and is mapped to `darkColorScheme`/`lightColorScheme`: deep-black surfaces, engraved-gold `primary`, a 40 % gold `outline` for hairlines and warm ivory text. `outline` is a border token — secondary text uses `onSurfaceVariant`. Titles and card names are serif; body copy and buttons stay sans.

**Card artwork** is loaded from `assets/cards` by `rememberCardArtwork(cardId)`, which decodes the WebP with `BitmapFactory` and keeps the `ImageBitmap` in `remember`. If an asset is missing the UI falls back to a text tile, so a reading never fails because of an image.

**Navigation** uses Navigation Compose. While signed in, `TarotApp` hosts eight routes (`home`, `result`, `more`, `blog`, `article/{slug}`, `about`, `privacy`, `licenses`); the `NavController` lives in `MainActivity` alongside the `ViewModel`, ensuring both share the same lifecycle scope. Secondary screens hang off a single `Más` entry point, so the home screen gains one access point instead of four.

**Public blog.** The blog is public content, so it must not depend on a session. When there is no session, `PublicNavHost` replaces the login screen with its own small graph (`login`, `blog`, `article/{slug}`), and the login screen links to it. Both graphs reuse the same `BlogScreen`/`ArticleScreen`, but the public one builds `BlogViewModel`/`ArticleViewModel` without a `tokenProvider`: `BlogApiService` reads published rows from PostgREST with the anon key alone, and RLS only exposes `published = true`. The article body is rendered by a minimal Markdown parser (`ui/blog/Markdown.kt`) that supports `##` headings, `-` lists, `**bold**` and `*italic*` — no new dependency.

---

## Key Design Decisions

**Why no Hilt/Koin?**
The dependency graph is shallow (one repository, one service, one engine). Manual injection via constructor defaults keeps the project readable without framework overhead. This is a deliberate tradeoff for a project of this scope.

**Why StateFlow over LiveData?**
StateFlow integrates naturally with Kotlin coroutines and Compose's `collectAsState()`. It also has a well-defined initial value, which eliminates null-safety boilerplate.

**Why is the AI prompt in the domain layer, not a resource file?**
The system prompt is tightly coupled to the domain logic (it references specific archetypes and interpretation rules). Keeping it in `ReadingApiService` makes it easier to version and test alongside the service that uses it.

**Why no image-loading library?**
The app ships 22 fixed assets and shows at most seven at once, so Coil or Glide would add a dependency, a cache and a background pipeline for no real benefit. `BitmapFactory` inside `remember` is enough and keeps the APK free of extra libraries.
