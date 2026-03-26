#!/data/data/com.termux/files/usr/bin/bash
# Install a specific Ollama model
# Usage: ./install_model.sh llama3.2:3b

MODEL="${1:-llama3.2:3b}"

if ! command -v ollama &>/dev/null; then
    echo "Error: Ollama not installed. Run setup_termux.sh first."
    exit 1
fi

# Check if Ollama is running
if ! curl -s http://localhost:11434/api/version > /dev/null 2>&1; then
    echo "Starting Ollama..."
    ollama serve &
    sleep 5
fi

echo "Pulling model: $MODEL"
ollama pull "$MODEL"
echo "Done! Model $MODEL is now available."

# Show disk usage
df -h "$HOME/.ollama/models" 2>/dev/null || true
