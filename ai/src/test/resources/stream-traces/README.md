# Stream trace fixtures

Each directory contains two files:

- `events.jsonl`: one serialized `SseEvent` per line, recorded after the HTTP client finishes SSE framing and before the provider
  decodes it. Never record headers such as Authorization.
- `expected.json`: the stable semantic snapshot after `StreamChunkDecoder` and `StreamChunkHandler` finish.
  Volatile fields such as timestamps and random message ids are excluded.

When adding or updating a trace, keep the provider's `id`, `event` and `data` verbatim and review
`expected.json` manually before the first commit. Regular unit tests replay these files offline; no network.

After recording a new trace, regenerate the semantic snapshot by running the following in the `ai` module directory:

```bash
UPDATE_STREAM_TRACE_SNAPSHOTS=true ../gradlew testDebugUnitTest \
  --tests com.divinemaginmc.ai.provider.stream.StreamTraceReplayTest
```

The snapshot keeps tool-call IDs, full metadata, thinking text, tool names and arguments, and token usage. Image data stays in
`events.jsonl`; the snapshot only records MIME type, decoded byte count and SHA-256, avoiding duplicated Base64 blobs.
Gemini image traces additionally compare the provider's raw signature with the decoded metadata verbatim, verifying the signature
survives the streaming transformation unchanged.
