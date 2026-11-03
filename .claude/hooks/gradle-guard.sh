#!/bin/bash
# PreToolUse(Bash): keep Gradle build/test output out of the main conversation.
# Gradle tasks run by the main session are denied with a pointer to the
# android-test-runner subagent (Haiku). Calls from inside a subagent carry an
# agent_id in the hook input and are allowed.
input=$(cat)
[ -n "$GRADLE_GUARD_LOG" ] && printf '%s\n' "$input" >> "$GRADLE_GUARD_LOG"

cmd=$(printf '%s' "$input" | jq -r '.tool_input.command // empty')
agent=$(printf '%s' "$input" | jq -r '.agent_id // empty')

# Match only where gradlew runs as a command (line start, or after ; & | ( ), so text that merely
# mentions it (docs, heredocs, quoted strings) passes. Test cases: .claude/hooks/test-gradle-guard.sh
if printf '%s' "$cmd" | grep -Eq '(^|[;&|(])[[:space:]]*([^[:space:];&|`]*/)?gradlew[^|;&]*\b(assemble|build|test|check|lint|install|connected)'; then
  if [ -z "$agent" ]; then
    jq -n '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "deny",
      permissionDecisionReason: "Gradle build/test/lint/install runs go through the android-test-runner subagent (Haiku) to keep logs out of the main context. Use the Agent tool with subagent_type \"android-test-runner\" and say which tasks to run."}}'
  fi
fi
exit 0
