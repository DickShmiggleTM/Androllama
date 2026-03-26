#!/data/data/com.termux/files/usr/bin/bash
# Detect device capabilities and configure Ollama for optimal mobile performance

GREEN='\033[0;32m'
NC='\033[0m'

log() { echo -e "${GREEN}[Optimize]${NC} $1"; }

log "Detecting device capabilities..."

# RAM detection
TOTAL_RAM_KB=$(grep MemTotal /proc/meminfo | awk '{print $2}')
TOTAL_RAM_GB=$(echo "scale=1; $TOTAL_RAM_KB / 1024 / 1024" | bc)
FREE_RAM_KB=$(grep MemAvailable /proc/meminfo | awk '{print $2}')
FREE_RAM_GB=$(echo "scale=1; $FREE_RAM_KB / 1024 / 1024" | bc)

log "Total RAM: ${TOTAL_RAM_GB}GB, Available: ${FREE_RAM_GB}GB"

# CPU detection
CORES=$(nproc)
log "CPU cores: $CORES"

# Architecture
ARCH=$(uname -m)
log "Architecture: $ARCH"

# Determine optimal settings
if [ "$TOTAL_RAM_KB" -lt 4000000 ]; then
    # < 4GB RAM — ultra-light settings
    NUM_THREADS=2
    NUM_CTX=1024
    RECOMMENDED_MODELS="qwen2.5:0.5b llama3.2:1b"
    TIER="Low-end (<4GB RAM)"
elif [ "$TOTAL_RAM_KB" -lt 8000000 ]; then
    # 4-8GB RAM — mid settings
    NUM_THREADS=$((CORES / 2))
    NUM_CTX=2048
    RECOMMENDED_MODELS="llama3.2:1b llama3.2:3b qwen2.5:1.5b"
    TIER="Mid-range (4-8GB RAM)"
else
    # 8GB+ RAM — full settings
    NUM_THREADS=$((CORES * 2 / 3))
    NUM_CTX=4096
    RECOMMENDED_MODELS="llama3.2:3b qwen2.5:3b gemma2:2b phi3.5:mini"
    TIER="High-end (8GB+ RAM)"
fi

echo ""
echo "╔══════════════════════════════════════════════════════╗"
echo "║           Device Profile: $TIER"
echo "╠══════════════════════════════════════════════════════╣"
echo "║  RAM: ${TOTAL_RAM_GB}GB total, ${FREE_RAM_GB}GB available"
echo "║  CPU: $CORES cores ($ARCH)"
echo "║  Recommended threads: $NUM_THREADS"
echo "║  Recommended context: $NUM_CTX tokens"
echo "║  Recommended models: $RECOMMENDED_MODELS"
echo "╚══════════════════════════════════════════════════════╝"
echo ""

# Write optimized config
CONFIG_FILE="$HOME/.androllama/device_config.json"
cat > "$CONFIG_FILE" << EOF
{
    "device_tier": "$TIER",
    "total_ram_gb": $TOTAL_RAM_GB,
    "cpu_cores": $CORES,
    "architecture": "$ARCH",
    "recommended_num_threads": $NUM_THREADS,
    "recommended_num_ctx": $NUM_CTX,
    "recommended_models": $(echo $RECOMMENDED_MODELS | jq -R 'split(" ")')
}
EOF

log "Config written to $CONFIG_FILE"

# Apply Termux wake lock for inference
log "Applying Termux wake lock..."
termux-wake-lock 2>/dev/null && log "Wake lock acquired" || log "termux-api not installed, wake lock skipped"

echo ""
log "Optimization complete. Use these settings in the Androllama app's Settings screen."
