# locale-tui

TUI tool for managing Android locale string-file translations.

## Features

- Module picker screen
- Translation table showing every language
- AI auto-translation of missing entries
- Dead-entry detection and filtering
- Search filtering
- Entry editing and deletion

## Shortcuts

| Key | Action |
|--------|------|
| `Enter` | Select / edit |
| `t` | AI-translate missing entries |
| `d` | Toggle dead-entry filter |
| `m` | Toggle missing filter |
| `/` | Focus the search box |
| `Delete` | Delete entry |
| `s` | Save changes |
| `r` | Refresh data |
| `Escape` | Back / cancel |
| `q` | Quit |

## Running

```bash
cd locale-tui
uv run python src/main.py
```

## Testing the AI connection

```bash
cd locale-tui
uv run python src/main.py test-connection
```

## Configuration

Edit `config.yml` to configure the module list, language list, and translation settings.

Configure the OpenAI API in a `.env` file:

```
OPENAI_API_KEY=your_api_key
OPENAI_BASE_URL=https://api.openai.com/v1
```
