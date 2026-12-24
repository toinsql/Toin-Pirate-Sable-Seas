#!/usr/bin/env bash
# Põe out/ na pasta deste trabalho dentro da branch testes-ci, ou na que DESTINO ou RESULTADOS disser. Muitas máquinas escrevem nela, então tenta de novo quando perde a vez.
set -uo pipefail
JOB=$1
[ "${JOB%%:*}" = build ] && cp build/libs/*.jar out/ 2>/dev/null
mkdir -p out; find out -size +60M -delete; gzip -f out/run.log out/build.log out/Host.log out/Guest.log 2>/dev/null
echo "$GITHUB_SHA" > out/commit.txt
to=${DESTINO:-${RESULTADOS:-testes-ci}}
name=$(printf '%s' "$JOB" | tr -c 'A-Za-z0-9_\n' '-' | cut -c1-80)
url="https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY.git"
export GIT_AUTHOR_NAME=ci GIT_AUTHOR_EMAIL=ci@users.noreply.github.com GIT_COMMITTER_NAME=ci GIT_COMMITTER_EMAIL=ci@users.noreply.github.com
rm -rf /tmp/entrega && git init -q /tmp/entrega && cd /tmp/entrega
git remote add origin "$url"
git --work-tree="$GITHUB_WORKSPACE/out" add -A
tree=$(git write-tree)
for i in $(seq 1 15); do
  rm -f .git/index
  parent=
  if git fetch -q --depth 1 --filter=blob:none origin "$to" 2>/dev/null; then
    git read-tree FETCH_HEAD; parent="-p $(git rev-parse FETCH_HEAD)"
    git rm -r -q --cached --ignore-unmatch "$name" >/dev/null
  fi
  git read-tree --prefix="$name/" "$tree"
  c=$(git commit-tree "$(git write-tree --missing-ok)" $parent -m "$JOB em ${GITHUB_SHA:0:8}")
  git push -q origin "$c:refs/heads/$to" && exit 0
  sleep $((RANDOM%8+2))
done
exit 1
