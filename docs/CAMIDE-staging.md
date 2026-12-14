# StarTrack staging for CAM:IDE

This build is for a private infrastructure check on an Ubuntu VM. Use a fresh staging database and synthetic records only. Keep the original Windows VM, production DNS, SharePoint data and live credentials separate.

## First installation

Use Docker Engine with Compose v2 supporting `up --wait`, Git, OpenSSL and curl. The build needs access to Docker Hub, Maven Central and npm. Build on a dedicated host with memory headroom. A local build alongside another running preview exhausted a 3.8 GiB Docker VM. Run from a checkout of the reviewed staging revision. After publication, the branch can be obtained with `git clone --single-branch --branch codex/staging https://github.com/r7salek/StarTrack.git`. Record the commit with `git rev-parse HEAD`.

From the repository root, initialise credentials once under the deployment account. Keep the file private and back it up securely with the database. The script refuses to overwrite it.

```sh
install -d -m 700 "$HOME/.config/startrack"
sh scripts/init-staging-env.sh "$HOME/.config/startrack/.env.staging"
```

Use this function in each deployment shell. Always specify the staging file. The default Compose file runs the developer setup.

```sh
stage() {
  docker compose -p startrack-staging --env-file "$HOME/.config/startrack/.env.staging" -f compose.staging.yaml "$@"
}
stage config --quiet
COMPOSE_PARALLEL_LIMIT=1 stage build
stage up -d --wait --wait-timeout 300
stage ps -a
curl -fsS http://127.0.0.1:8420/ | grep -q app-root
curl -fsS http://127.0.0.1:8420/backend/api/all
```

Expect public content from the last check. The database initialiser, Flyway migration and grants jobs should exit successfully. The database, backend and frontend stay running. The frontend health check covers the page and API. Check failed jobs locally with `stage logs --tail 50 migrate grants backend frontend`. Avoid sharing logs, rendered Compose configuration or environment files without redaction.

## Access before release

Only the web server binds to the host at 127.0.0.1 on port 8420. Keep it private. The production Angular bundle uses the same origin for /backend/. Database and Java ports stay inside Docker. The application uses a separate database login without schema ownership. No administrator is created. The proxy blocks sign-up. Local password authentication still exists in the application. Remote PID and OAuth are disabled.

Before inviting colleagues, agree a dedicated HTTPS staging hostname with CAM:IDE. This build expects the site root. A path such as /StarTrack/ needs a routing review first. CAM:IDE will manage the University OIDC registration and restrict assignment to Reza’s approved list. Agree the redirect URI and transfer credentials through a secure channel. Implement and test OIDC, the HTTPS origin, reverse proxy and application roles before enabling access. Verify an authorised reviewer can sign in, an unlisted user is denied, and only designated reviewers can access import functions. Confirm the image vulnerability scan and backup policy before any real records are introduced.

## Maintenance

Use `stage stop` for a temporary pause. The project-scoped volume survives `stage down`. Never use the volume removal option on retained staging data. Keep the same project name, database credentials and volume across upgrades.

Before an update, stop writes and create a private backup outside the checkout.

```sh
umask 077
stage stop frontend backend
stage exec -T db pg_dump -U postgres -d starTrack -Fc > "$HOME/startrack-$(date -u +%Y%m%dT%H%M%SZ).dump"
```

Verify the backup by restoring to a separate database before migration. Record the previous revision and keep the environment file. Run the build and startup checks for the reviewed revision. If a migration fails, keep access closed, preserve the failed volume and restore the last verified backup into a fresh volume with the matching previous release. Avoid running older code against an upgraded schema.
