#!/bin/zsh
# fclaude for macOS - Claude Code through ccacc's FREE lane (127.0.0.1:8686): the free accounts, Haiku and Sonnet (Opus is mapped to Sonnet).
# The Mac counterpart of fclaude.bat: the same claude with the same settings, given this one process through flags and environment variables.
# What differs from claude: the endpoint and model names, no MCP tools, one line added to the system prompt, its own green theme. No status line (the .bat's is a Windows bun script).
# Usage:   fclaude [claude arguments]      (Sonnet by default; fclaude --model haiku for Haiku)
# Options: CCACC_FCLAUDE_PORT another port     CCACC_JOB tag this run: ccacc calls --job NAME
# The lanes must be on in ccacc (ccacc app running, then: ccacc lanes on). Install: copy to ~/.local/bin/fclaude and chmod +x.
export PATH="$HOME/.local/bin:$PATH"
PORT=${CCACC_FCLAUDE_PORT:-8686}
command -v claude >/dev/null || { echo "[ERROR] claude is not on the PATH." >&2; exit 1; }
lane_up() { curl -s -m 3 -o /dev/null "http://127.0.0.1:$PORT/v1/models"; }
if ! lane_up; then
  # Start the resident app when it is not running. INTERIM (ccsuite PRP 100/102): until a ccacc release carries cdpai-curlimpersonate 1.0.1 (setopt long options on Apple silicon), a fixed jar is run directly;
  # delete this jar branch when the release is out and use plain `ccacc app`.
  FIXED="$HOME/ccsuite/ccacc/ccacc-fixed.jar"
  echo "[fclaude] starting ccacc ..." >&2
  if [ -f "$FIXED" ]; then nohup java -Xms16m -Xmx256m -XX:+UseSerialGC --enable-native-access=ALL-UNNAMED -jar "$FIXED" app > /tmp/ccacc-app.log 2>&1 &
  else nohup ccacc app > /tmp/ccacc-app.log 2>&1 &
  fi
  for i in {1..40}; do sleep 2; lane_up && break; done
  ccacc lanes on >/dev/null 2>&1
fi
lane_up || { echo "[ERROR] nothing answers on 127.0.0.1:$PORT: start ccacc and switch the lanes on with: ccacc lanes on. (log: /tmp/ccacc-app.log)" >&2; exit 1; }

D="$HOME/ccsuite/ccacc/fclaude"
mkdir -p "$D" "$HOME/.claude/themes"

# The theme is a file in Claude Code's own themes folder (the only place it reads a custom theme from); added once, never changed.
[ -f "$HOME/.claude/themes/fclaude.json" ] || cat > "$HOME/.claude/themes/fclaude.json" <<'EOF'
{
  "name": "fclaude (green)",
  "base": "dark-ansi",
  "overrides": {
    "claude": "#7bd88f",
    "claudeShimmer": "#b6f0c2",
    "promptBorder": "#7bd88f",
    "promptBorderShimmer": "#b6f0c2",
    "permission": "#5fd38d",
    "permissionShimmer": "#9fe8bb",
    "suggestion": "#8fe3a8",
    "success": "#7bd88f",
    "planMode": "#5fd38d",
    "autoAccept": "#7bd88f",
    "rate_limit_fill": "#5fd38d",
    "briefLabelClaude": "#7bd88f",
    "briefLabelYou": "#b6f0c2",
    "userMessageBackground": "#1f5133",
    "userMessageBackgroundHover": "#276741",
    "bashMessageBackgroundColor": "#26603c",
    "memoryBackgroundColor": "#2d6e46",
    "selectionBg": "#2f7a4d",
    "composerSidebarBackground": "#173d28"
  }
}
EOF

echo '{ "mcpServers": {} }' > "$D/mcp.json"
cat > "$D/settings.json" <<EOF
{
  "theme": "custom:fclaude",
  "env": {
    "ANTHROPIC_BASE_URL": "http://127.0.0.1:$PORT",
    "ANTHROPIC_AUTH_TOKEN": "ccacc-local",
    "ANTHROPIC_MODEL": "claude-sonnet-5-5",
    "ANTHROPIC_DEFAULT_SONNET_MODEL": "claude-sonnet-5-5",
    "ANTHROPIC_DEFAULT_HAIKU_MODEL": "claude-haiku-5-5",
    "ANTHROPIC_DEFAULT_OPUS_MODEL": "claude-sonnet-5-5",
    "ANTHROPIC_SMALL_FAST_MODEL": "claude-haiku-5-5"
  },
  "hooks": {
    "Stop": [
      { "hooks": [ { "type": "command", "command": "ccacc stop-gate", "timeout": 10 } ] }
    ]
  }
}
EOF

export ANTHROPIC_BASE_URL="http://127.0.0.1:$PORT"
export ANTHROPIC_AUTH_TOKEN="ccacc-local"
export ANTHROPIC_MODEL="claude-sonnet-5-5"
export ANTHROPIC_DEFAULT_SONNET_MODEL="claude-sonnet-5-5"
export ANTHROPIC_DEFAULT_HAIKU_MODEL="claude-haiku-5-5"
export ANTHROPIC_DEFAULT_OPUS_MODEL="claude-sonnet-5-5"
export ANTHROPIC_SMALL_FAST_MODEL="claude-haiku-5-5"
[ -n "$CCACC_JOB" ] && export ANTHROPIC_CUSTOM_HEADERS="x-ccacc-job: $CCACC_JOB"

# Compaction (PRP 86 R3): the window is the lane's own compactTokens; 425000 when ccacc cannot say.
C=$(ccacc lanes limits 2>/dev/null | sed -n 's/^compactTokens=//p' | head -1)
export CLAUDE_CODE_AUTO_COMPACT_WINDOW="${C:-425000}"

exec claude --settings "$D/settings.json" --strict-mcp-config --mcp-config "$D/mcp.json" --append-system-prompt "This is fclaude: Claude Code on a plan that does not support the Opus model." "$@"
