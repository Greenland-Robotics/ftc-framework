#!/bin/bash
# Replays .github/workflows/ci.yml's run steps on a copy of the repo at $1.
set -e
name=$(basename "$1")
rm -rf /tmp/ci-$name && cp -R "$1" /tmp/ci-$name && cd /tmp/ci-$name
git config --global --add safe.directory '*'
rm -rf build */build .gradle
# Pull each step's run: block out of the workflow and run it in order
python3 - <<'PY' > /tmp/steps-$name.sh
import re
s = open('.github/workflows/ci.yml').read()
for m in re.finditer(r"- name: (.*?)\n(?:\s+#.*\n)*\s+run: (\|\n((?:          .*\n|\s*\n)+)|(.*)\n)", s):
    body = m.group(3) if m.group(3) else m.group(4)
    body = "\n".join(l[10:] if l.startswith("          ") else l for l in body.splitlines())
    print(f'echo "#### {m.group(1)}"')
    print("set -e")
    print(body.replace("./gradlew --console=plain", "./gradlew --console=plain -q"))
PY
bash -e /tmp/steps-$name.sh
echo "#### ALL STEPS PASSED for $name"
