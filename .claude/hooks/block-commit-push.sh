#!/bin/bash
# Claude가 git commit / git push를 실행하지 못하게 막는다. (exit 2 = 차단)
# 명령어 문자열 검사라서 모든 우회를 막지는 못한다.
if ! command=$(jq -er '.tool_input.command'); then
  echo "명령을 확인할 수 없어 차단했습니다. jq 설치 여부를 확인하세요." >&2
  exit 2
fi

pattern='(^|[^[:alnum:]_-])git([[:space:]]+(-[Cc][[:space:]]+[^[:space:]]+|-[^[:space:]]+))*[[:space:]]+(commit|push)([^[:alnum:]_-]|$)'
if grep -Eq "$pattern" <<< "$command"; then
  echo "git commit과 git push는 차단되어 있습니다. 우회하지 말고, 실행할 명령을 사용자에게 알려주세요." >&2
  exit 2
fi
exit 0
