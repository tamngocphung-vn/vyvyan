#!/bin/bash
# Pipe-tests for gradle-guard.sh. Run: bash .claude/hooks/test-gradle-guard.sh
# (Kept in a file because a Bash command that contains these cases would trip the hook itself.)
H="$(dirname "$0")/gradle-guard.sh"
fail=0
t() {
  local expected=$1 command=$2 agent=${3:-}
  local r
  r=$(jq -n --arg c "$command" --arg a "$agent" '{tool_name:"Bash",tool_input:{command:$c}} + (if $a == "" then {} else {agent_id:$a} end)' \
    | "$H" | jq -r '.hookSpecificOutput.permissionDecision // "allow"')
  r=${r:-allow} # the hook prints nothing when it allows
  if [ "$r" = "$expected" ]; then echo "ok    $expected  ${command:0:70}"; else echo "FAIL  expected $expected, got $r: ${command:0:70}"; fail=1; fi
}

# Real Gradle runs from the main session: denied.
t deny  './gradlew assembleDebug'
t deny  'cd /x && ./gradlew --console=plain testDebugUnitTest 2>&1 | tail'
t deny  'export J=1; ./gradlew lintDebug | tail'
t deny  $'echo hi\n./gradlew installDebug'
t deny  '(./gradlew connectedDebugAndroidTest)'

# Same runs from a subagent: allowed.
t allow './gradlew assembleDebug' 'agent-123'

# Mentions in text, read-only tasks, other commands: allowed.
t allow $'python3 - <<\'EOF\'\ns = "Build with the runner: `./gradlew assembleRelease`"\nEOF'
t allow 'echo "run ./gradlew assembleDebug later"'
t allow './gradlew -q :app:dependencies --configuration debugAndroidTestRuntimeClasspath'
t allow './gradlew --version'
t allow 'git status'

exit $fail
