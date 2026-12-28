#!/bin/bash
# Claude가 작업을 마칠 때 src/main에 커밋 안 된 변경이 있으면 전체 검사를 돌린다.
# tdd의 실패하는 테스트 단계와 부딪히지 않도록 수정할 때마다 돌리지는 않는다.
active=$(jq -r '.stop_hook_active // false')
[ "$active" = "true" ] && exit 0 # 무한 반복 방지

cd "$CLAUDE_PROJECT_DIR" || exit 0
[ -x ./gradlew ] || exit 0
[ -n "$(git status --porcelain -- src/main)" ] || exit 0

if ! output=$(./gradlew check 2>&1); then
  echo "./gradlew check가 실패했습니다. 원인을 고치세요." >&2
  tail -n 60 <<< "$output" >&2
  exit 2
fi
exit 0
