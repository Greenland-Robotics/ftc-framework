#!/bin/sh
# Starts the home page in the background in the dev container, and waits until it's up. If this
# ended sooner, VS Code would close its terminal and take the page down with it.
cd "$(dirname "$0")/../.." || exit 1
: > /tmp/home.log
setsid nohup java scripts/home/Home.java >> /tmp/home.log 2>&1 < /dev/null &
for _ in $(seq 120); do
    if grep -q "http://localhost" /tmp/home.log; then
        cat /tmp/home.log
        exit 0
    fi
    sleep 0.5
done
echo "The home page didn't start. Show this to a mentor:"
cat /tmp/home.log
exit 1
