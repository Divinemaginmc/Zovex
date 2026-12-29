# trace-cli

Generates replayable `events.jsonl` for the `ai` module from real provider SSE responses.
The CLI records only the post-framing SSE `id`, `event`, `data`, and `retryMillis` —
never request headers or API keys.

Supported providers:

- `openai-responses`
- `openai-chat`
- `claude`
- `google-generateContent`
- `google-interactions`

## Setup

```bash
cd trace-cli
bun install
cp .env.example .env
```

Fill in the keys you want to use in `.env`:

```dotenv
OPENAI_API_KEY=...
ANTHROPIC_API_KEY=...
GEMINI_API_KEY=...
DEEPSEEK_API_KEY=...
```

`.env` is already excluded by the subproject's `.gitignore`. A single trace can also point
`apiKeyEnv` at a different environment variable name.

## Recording traces

Edit `traces.yml` to pick the provider, model, and request body to record.

List the parsed cases:

```bash
bun run trace -- traces.yml --list
```

Inspect the redacted actual request without touching the network:

```bash
bun run trace -- traces.yml --case openai-responses-tool --dry-run
```

Record one case or all of them:

```bash
bun run trace -- traces.yml --case openai-responses-tool
bun run trace -- traces.yml
```

Existing files are not overwritten by default. To re-record deliberately:

```bash
bun run trace -- traces.yml --case openai-responses-tool --force
```

The CLI writes to a temp file first and atomically replaces the target `events.jsonl`
only after the request and SSE parsing have fully succeeded.

## YAML format

```yaml
version: 1
defaults:
  outputRoot: ../ai/src/test/resources/stream-traces/generated
  timeoutMs: 120000
  headers: {}

traces:
  - name: responses-tool
    provider: openai-responses
    model: gpt-5.6
    apiKeyEnv: OPENAI_API_KEY
    # Optional: override the provider's default auth, e.g. OpenRouter Anthropic Messages uses Bearer.
    auth:
      header: Authorization
      scheme: Bearer
    baseUrl: https://api.openai.com/v1
    # endpoint is optional: a path relative to baseUrl or a full URL.
    endpoint: /responses
    # output is optional; defaults to outputRoot/provider/name/events.jsonl.
    output: ../ai/src/test/resources/stream-traces/openai-responses/responses-tool/events.jsonl
    headers: {}
    timeoutMs: 120000
    body:
      store: false
      input:
        - role: user
          content: Call the weather tool for Paris.
      tools:
        - type: function
          name: weather
          description: Get weather for a city.
          parameters:
            type: object
            properties:
              city:
                type: string
            required: [city]
            additionalProperties: false
```

The CLI automatically adds each provider's required auth headers and forces `stream: true`
for OpenAI, Claude, and Google Interactions requests. `google-generateContent` uses
`:streamGenerateContent?alt=sse` with the model name only in the URL; `google-interactions`
uses `/interactions` with the model name in the body. Interactions also supports omitting
`model` and specifying an Agent directly via `body.agent`.

After recording, you still need to hand-write the matching `expected.json` and add the
directory to `StreamTraceReplayTest`.
