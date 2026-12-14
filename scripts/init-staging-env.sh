#!/bin/sh
set -eu
umask 077
set -C
file=${1:?Provide a new private env file path outside the checkout}
owner=$(openssl rand -hex 32)
app=$(openssl rand -hex 32)
token=$(openssl rand -hex 64)
printf 'STAGING_OWNER_PASSWORD=%s\nSTAGING_APP_PASSWORD=%s\nSTAGING_TOKEN_SECRET=%s\n' "$owner" "$app" "$token" > "$file"
