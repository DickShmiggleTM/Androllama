#!/data/data/com.termux/files/usr/bin/bash
# ════════════════════════════════════════════════════════════════════════════════
# Androllama – Termux Backend Setup Script
# Run this inside Termux on your Android device
# ════════════════════════════════════════════════════════════════════════════════

set -e

GREEN='\033[0;32m'
CYAN='\033[0;36m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'

log() { echo -e "${GREEN}[Androllama]${NC} $1"; }
info() { echo -e "${CYAN}[INFO]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

echo ""
echo -e "${GREEN}╔══════════════════════════════════════════╗${NC}"
echo -e "${GREEN}║       Androllama Termux Setup            ║${NC}"
echo -e "${GREEN}╚══════════════════════════════════════════╝${NC}"
echo ""

# ── 1. Update Termux packages ──────────────────────────────────────────────────
log "Updating Termux packages..."
pkg update -y && pkg upgrade -y

# ── 2. Install required packages ──────────────────────────────────────────────
log "Installing required packages..."
pkg install -y \
    curl \
    wget \
    git \
    python \
    python-pip \
    nodejs \
    bc \
    jq \
    openssh \
    termux-api \
    termux-services

# ── 3. Install Python packages ─────────────────────────────────────────────────
log "Installing Python packages..."
pip install --upgrade pip
pip install \
    requests \
    beautifulsoup4 \
    lxml \
    numpy \
    ollama

# ── 4. Install Ollama ──────────────────────────────────────────────────────────
log "Installing Ollama..."
if command -v ollama &>/dev/null; then
    info "Ollama already installed: $(ollama --version)"
else
    # Install via the official installer
    curl -fsSL https://ollama.com/install.sh | sh

    # Alternative: Download binary directly for ARM64
    if ! command -v ollama &>/dev/null; then
        warn "Standard install failed, trying direct binary..."
        ARCH=$(uname -m)
        if [ "$ARCH" = "aarch64" ]; then
            OLLAMA_URL="https://github.com/ollama/ollama/releases/latest/download/ollama-linux-arm64"
        else
            error "Unsupported architecture: $ARCH. Androllama requires arm64."
        fi
        wget -O "$PREFIX/bin/ollama" "$OLLAMA_URL"
        chmod +x "$PREFIX/bin/ollama"
    fi
fi

log "Ollama version: $(ollama --version)"

# ── 5. Configure Ollama service ────────────────────────────────────────────────
log "Configuring Ollama as a Termux service..."
mkdir -p "$PREFIX/var/service/ollama"
mkdir -p "$PREFIX/var/service/ollama/log"

cat > "$PREFIX/var/service/ollama/run" << 'EOF'
#!/data/data/com.termux/files/usr/bin/sh
exec ollama serve 2>&1
EOF

cat > "$PREFIX/var/service/ollama/log/run" << 'EOF'
#!/data/data/com.termux/files/usr/bin/sh
exec svlogd -tt /data/data/com.termux/files/home/.ollama/logs
EOF

chmod +x "$PREFIX/var/service/ollama/run"
chmod +x "$PREFIX/var/service/ollama/log/run"
mkdir -p "$HOME/.ollama/logs"

# ── 6. Configure Ollama environment ───────────────────────────────────────────
log "Configuring Ollama environment..."
SHELL_RC="$HOME/.bashrc"
if [ -f "$HOME/.zshrc" ]; then
    SHELL_RC="$HOME/.zshrc"
fi

cat >> "$SHELL_RC" << 'EOF'

# ── Androllama / Ollama Configuration ────────────────────────────────────────
export OLLAMA_HOST="0.0.0.0:11434"
export OLLAMA_MODELS="$HOME/.ollama/models"
export OLLAMA_NUM_PARALLEL=1         # 1 for mobile, save memory
export OLLAMA_MAX_LOADED_MODELS=1    # Only 1 model loaded at a time on mobile
export OLLAMA_KEEP_ALIVE="5m"        # Unload model after 5 minutes idle

# Quick start/stop
alias ollama-start='sv up ollama && echo "Ollama started"'
alias ollama-stop='sv down ollama && echo "Ollama stopped"'
alias ollama-status='sv status ollama'
alias ollama-logs='tail -f ~/.ollama/logs/current'
EOF

source "$SHELL_RC" 2>/dev/null || true

# ── 7. Create Androllama tools directory ──────────────────────────────────────
log "Creating tools directory..."
mkdir -p "$HOME/.androllama/tools"
mkdir -p "$HOME/.androllama/rag"
mkdir -p "$HOME/.androllama/cache"

# ── 8. Install tool helper scripts ────────────────────────────────────────────
log "Installing tool helper scripts..."

# Web scraper tool
cat > "$HOME/.androllama/tools/web_fetch.py" << 'PYEOF'
#!/data/data/com.termux/files/usr/bin/python3
"""Web page fetcher for Androllama tools."""
import json
import sys
import requests
from bs4 import BeautifulSoup

def fetch_page(url: str, max_chars: int = 4000) -> str:
    headers = {"User-Agent": "Mozilla/5.0 (Android 15) AppleWebKit/537.36"}
    r = requests.get(url, headers=headers, timeout=15)
    r.raise_for_status()
    soup = BeautifulSoup(r.text, "lxml")
    # Remove scripts, styles, nav
    for tag in soup(["script", "style", "nav", "footer", "header", "aside"]):
        tag.decompose()
    text = soup.get_text(separator=" ", strip=True)
    return text[:max_chars]

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: web_fetch.py <url>")
        sys.exit(1)
    url = sys.argv[1]
    print(fetch_page(url))
PYEOF
chmod +x "$HOME/.androllama/tools/web_fetch.py"

# DuckDuckGo search tool
cat > "$HOME/.androllama/tools/ddg_search.py" << 'PYEOF'
#!/data/data/com.termux/files/usr/bin/python3
"""DuckDuckGo HTML search for Androllama."""
import sys
import requests
from bs4 import BeautifulSoup
import json

def search(query: str, max_results: int = 5) -> list:
    url = f"https://html.duckduckgo.com/html/?q={requests.utils.quote(query)}"
    headers = {"User-Agent": "Mozilla/5.0 (Android 15) AppleWebKit/537.36"}
    r = requests.get(url, headers=headers, timeout=15)
    soup = BeautifulSoup(r.text, "lxml")
    results = []
    for result in soup.select(".result__body")[:max_results]:
        title = result.select_one(".result__title")
        snippet = result.select_one(".result__snippet")
        url_el = result.select_one(".result__url")
        if title:
            results.append({
                "title": title.get_text(strip=True),
                "snippet": snippet.get_text(strip=True) if snippet else "",
                "url": url_el.get_text(strip=True) if url_el else ""
            })
    return results

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: ddg_search.py <query>")
        sys.exit(1)
    query = " ".join(sys.argv[1:])
    results = search(query)
    for r in results:
        print(f"Title: {r['title']}")
        print(f"URL: {r['url']}")
        print(f"Snippet: {r['snippet']}")
        print("---")
PYEOF
chmod +x "$HOME/.androllama/tools/ddg_search.py"

# ── 9. Create startup script ───────────────────────────────────────────────────
log "Creating startup script..."
cat > "$HOME/.androllama/start.sh" << 'EOF'
#!/data/data/com.termux/files/usr/bin/bash
# Start Androllama backend services

echo "Starting Ollama..."
export OLLAMA_HOST="0.0.0.0:11434"
export OLLAMA_NUM_PARALLEL=1
export OLLAMA_MAX_LOADED_MODELS=1

# Start Ollama in background
ollama serve &
OLLAMA_PID=$!
echo "Ollama PID: $OLLAMA_PID"

# Wait for Ollama to be ready
echo -n "Waiting for Ollama..."
for i in $(seq 1 30); do
    if curl -s http://localhost:11434/api/version > /dev/null 2>&1; then
        echo " Ready!"
        break
    fi
    sleep 1
    echo -n "."
done

echo ""
echo "╔════════════════════════════════════════╗"
echo "║  Androllama backend is ready!          ║"
echo "║  Ollama: http://localhost:11434        ║"
echo "╚════════════════════════════════════════╝"
echo ""
echo "Press Ctrl+C to stop Ollama"
wait $OLLAMA_PID
EOF
chmod +x "$HOME/.androllama/start.sh"

# ── 10. Pull a starter model ───────────────────────────────────────────────────
log "Pulling a lightweight starter model (qwen2.5:0.5b)..."
info "This is the smallest usable model (~400MB). Pull others from the app."
read -p "Pull qwen2.5:0.5b now? [Y/n] " -r
echo
if [[ ! $REPLY =~ ^[Nn]$ ]]; then
    ollama serve &
    sleep 3
    ollama pull qwen2.5:0.5b
    pkill -f "ollama serve" 2>/dev/null || true
    log "Model pulled successfully!"
fi

# ── 11. Setup wake lock ────────────────────────────────────────────────────────
log "Setting up Termux wake lock to prevent CPU throttling..."
info "Run 'termux-wake-lock' before starting long inference sessions."

# ── Done ────────────────────────────────────────────────────────────────────────
echo ""
echo -e "${GREEN}╔══════════════════════════════════════════════════════╗${NC}"
echo -e "${GREEN}║           Setup Complete!                            ║${NC}"
echo -e "${GREEN}║                                                      ║${NC}"
echo -e "${GREEN}║  To start Ollama:                                    ║${NC}"
echo -e "${GREEN}║    ~/.androllama/start.sh                            ║${NC}"
echo -e "${GREEN}║  Or: ollama serve                                    ║${NC}"
echo -e "${GREEN}║                                                      ║${NC}"
echo -e "${GREEN}║  Then open the Androllama app!                       ║${NC}"
echo -e "${GREEN}╚══════════════════════════════════════════════════════╝${NC}"
echo ""
