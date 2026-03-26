# Androllama

**A full-featured Android UI and agentic runtime for Ollama, powered by Termux.**

Run local LLMs on your Android device with a modern chat interface, tool use, RAG, web search, and full extensibility — all offline-first.

---

## Features

| Feature | Description |
|---------|-------------|
| 💬 **Chat** | Multi-turn conversations with streaming token output |
| 🤖 **Multi-model** | Switch models per conversation; pull new models in-app |
| 🔧 **Tool Use** | Define and execute shell, Python, or Node.js tools |
| 📚 **RAG** | Ingest PDFs, text, and markdown; vector search via Ollama embeddings |
| 🌐 **Web Search** | Optional DuckDuckGo scraping or Brave Search API |
| 📡 **Agentic Loop** | Multi-step tool execution with automatic context management |
| 🎨 **Material 3 UI** | Dark/light theme, dynamic color (Android 12+) |
| 📊 **Logs** | Built-in debug log viewer with level filtering |

---

## Architecture

```
┌─────────────────────────────────────────────┐
│           Android App (Androllama)           │
│                                             │
│  Chat UI ──► ChatViewModel ──► SendMessageUseCase
│                                    │
│                    ┌───────────────┼──────────────────┐
│                    │               │                  │
│              OllamaClient    ToolExecution       RagRepository
│                    │               │                  │
│               HTTP/NDJSON    Shell/Python/Node    SQLite + Vectors
└────────────────────│───────────────────────────────────┘
                     │ localhost:11434
┌────────────────────▼────────────────────────┐
│              Termux (Android)                │
│                                             │
│   ollama serve ──► /api/chat                │
│                 ──► /api/generate           │
│                 ──► /api/embeddings         │
│                 ──► /api/tags               │
└─────────────────────────────────────────────┘
```

---

## Quick Start

### Step 1: Set up Termux

1. Install [Termux](https://f-droid.org/en/packages/com.termux/) from F-Droid (not Play Store)
2. Install [Termux:API](https://f-droid.org/en/packages/com.termux.api/) for device integration
3. Open Termux and run:

```bash
curl -fsSL https://raw.githubusercontent.com/dickshmiggletm/androllama/main/scripts/setup_termux.sh | bash
```

Or manually clone and run:
```bash
pkg install git
git clone https://github.com/dickshmiggletm/androllama.git
cd androllama
bash scripts/setup_termux.sh
```

### Step 2: Start Ollama

```bash
~/.androllama/start.sh
# or simply:
ollama serve
```

### Step 3: Install & open the app

Install the APK from the [Releases](../../releases) page and open **Androllama**.

On first launch:
1. The app will check Ollama connectivity at `http://localhost:11434`
2. Go to **Models** tab → pull a model (e.g. `llama3.2:3b`)
3. Start chatting!

---

## Recommended Models for Android

| Model | Size | Use Case |
|-------|------|----------|
| `qwen2.5:0.5b` | ~400MB | Ultra-lightweight, fast |
| `llama3.2:1b` | ~800MB | Fast general purpose |
| `llama3.2:3b` | ~2GB | Best balance (4GB+ RAM) |
| `qwen2.5:3b` | ~1.9GB | Multilingual, reasoning |
| `gemma2:2b` | ~1.6GB | Google's efficient model |
| `phi3.5:mini` | ~2.2GB | Strong for small size |
| `nomic-embed-text` | ~300MB | Embedding model for RAG |

---

## Tool Creation Guide

Tools are scripts that the LLM can call. Define them in the **Tools** tab.

### Tool Definition Format

```json
{
  "name": "my_tool",
  "description": "What this tool does",
  "commandType": "python",
  "commandContent": "print(_ARGS['input'])",
  "inputSchemaJson": {
    "type": "object",
    "properties": {
      "input": {
        "type": "string",
        "description": "Input parameter"
      }
    },
    "required": ["input"]
  }
}
```

### Command Types

| Type | Runtime | Notes |
|------|---------|-------|
| `shell` | `/bin/sh` | Use `{{param}}` for substitution |
| `python` | `python3` | Access args via `_ARGS` dict |
| `node` | `node` | Access args via `_ARGS` object |
| `builtin` | App-native | Built-in tools (datetime, sysinfo) |

### Shell Tool Example

```bash
#!/bin/sh
# Available as template variable: {{query}}
curl -s "https://api.example.com/search?q={{query}}" | jq '.results[0].text'
```

### Python Tool Example

```python
# _ARGS is automatically injected as a dict
import requests
url = _ARGS['url']
response = requests.get(url, timeout=10)
print(response.text[:2000])
```

---

## RAG Usage Guide

1. **Add Documents**: Tap **+** in the RAG tab → select PDF, TXT, or MD files
2. **Wait for indexing**: Documents are chunked and embedded using your selected embedding model
3. **Enable RAG in chat**: Tap the **⋮** menu in a chat → "Enable RAG"
4. **Chat**: The app automatically retrieves relevant chunks and injects them as context

### Best Practices

- Use `nomic-embed-text` or `mxbai-embed-large` as embedding models
- Keep documents under 50MB for best performance
- Use meaningful collection names to organize documents
- RAG top-k (default: 3) controls how many chunks are injected per query

---

## Settings Reference

| Setting | Default | Description |
|---------|---------|-------------|
| Ollama URL | `http://localhost:11434` | Ollama API base URL |
| Embedding Model | `nomic-embed-text` | Model used for RAG embeddings |
| Temperature | `0.7` | Creativity (0 = deterministic, 2 = chaotic) |
| Context Length | `4096` | Max tokens in context window |
| CPU Threads | `4` | Number of threads for inference |
| Web Search | off | Enable DuckDuckGo/Brave search |
| Tools | on | Allow LLM to call tools |
| RAG | off | Inject document context |
| Streaming | on | Stream tokens as they generate |

---

## Performance Tips

Run `scripts/optimize_for_mobile.sh` to auto-detect your device and get recommendations.

**General tips:**
- Use quantized models (`:q4`, `:q3_K_M` variants)
- Enable Termux wake lock: `termux-wake-lock`
- Keep `OLLAMA_NUM_PARALLEL=1` and `OLLAMA_MAX_LOADED_MODELS=1`
- Close background apps before inference
- Use `num_ctx` of 1024–2048 on low-RAM devices (<6GB)

---

## Troubleshooting

### "Cannot connect to Ollama"
1. Open Termux → run `ollama serve`
2. Verify: `curl http://localhost:11434/api/version`
3. Check Ollama URL in Settings (should be `http://localhost:11434`)

### Model pulls failing
- Check storage space: `df -h ~/.ollama`
- Ensure internet access in Termux: `curl -s google.com`

### Out of memory during inference
- Use a smaller model (e.g. `qwen2.5:0.5b`)
- Reduce context length in Settings
- Enable OLLAMA_MAX_LOADED_MODELS=1

### RAG indexing stuck
- Ensure embedding model is installed: `ollama list`
- Pull embedding model: `ollama pull nomic-embed-text`

---

## Building from Source

```bash
# Prerequisites: Android Studio, JDK 17
git clone https://github.com/dickshmiggletm/androllama.git
cd androllama
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

For a release APK:
```bash
./gradlew assembleRelease
```

---

## License

MIT License — see [LICENSE](LICENSE)
