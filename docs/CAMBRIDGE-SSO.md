# Cambridge sign-in on private staging

Keep the CAM:IDE network and web server restrictions in place during testing. Only use synthetic project data. The University group controls admission. StarTrack controls individual permissions.

## 1. Confirm Entra configuration

Use a single-tenant Microsoft Entra web application, v2.0 endpoints and assignment required for the approved OTR group. Register the exact HTTPS redirect URI shown below.

```
https://startrack.staging.camide.org.uk/backend/login/oauth2/code/cambridge
```

In Token configuration, enable **Groups assigned to the application** with **Group ID** in the **ID token**. Use direct group membership. Confirm the token includes the assigned group's object ID in the `groups` array. Assignment alone does not guarantee this claim. Missing, incomplete or nonmatching membership denies sign-in. StarTrack does not call Microsoft Graph.

The application requests openid, profile and email. It reads the tenant and user object IDs from the signed ID token to recognise returning users. No individual ID list is required. New users need an email address in email or preferred_username. A local email collision requires manual reconciliation. Changing an email claim never links or overwrites an existing account.

Use separate callback paths and cookies for the web server and app. Forward /backend/ with query strings and Set-Cookie intact, disable callback query logging and avoid caching API responses. The container proxy removes the /backend prefix.

## 2. Prepare the server

Use the reviewed release that includes compose.cambridge.yaml and scripts/first-cambridge-admin.sql. Record the current revision and take a verified database backup before applying migration V7. Use the existing Compose project name, volume and deployment environment file. Keep the database and signing keys unchanged. Add the following to the private file with mode 600, replacing the examples on the VM. Rotate the provisional secret before testing. Never put the completed file in Git or send it by email.

```dotenv
STARTRACK_CAMBRIDGE_ORIGIN=https://startrack.staging.camide.org.uk
STARTRACK_CAMBRIDGE_TENANT=<University tenant GUID>
STARTRACK_CAMBRIDGE_CLIENT_ID=<web application client GUID>
STARTRACK_CAMBRIDGE_GROUP_ID=<approved group object GUID>
STARTRACK_CAMBRIDGE_CLIENT_SECRET=''
```

Set the secret inside single quotes. The overlay enables Cambridge mode. Remove obsolete STARTRACK_CAMBRIDGE_MEMBERS and STARTRACK_CAMBRIDGE_INITIAL_ADMIN entries. No bootstrap password is used.

## 3. Deploy from the checkout

Use the original staging project name and environment path if they differ from these defaults. Keep both Compose files in every command. The base file alone uses local authentication.

```sh
cambridge_stage() {
  docker compose -p startrack-staging --env-file "$HOME/.config/startrack/.env.staging" \
    -f compose.staging.yaml -f compose.cambridge.yaml "$@"
}
cambridge_stage config --quiet
COMPOSE_PARALLEL_LIMIT=1 cambridge_stage build
cambridge_stage up -d --wait --wait-timeout 300
cambridge_stage ps -a
```

Confirm the web page shows University sign-in and that an unassigned person cannot access it. If access fails, keep the site restricted. Check group claims, assignment and the redirect URI privately. Do not send tokens or rendered Compose configuration. After a credential rotation update the private environment and rerun the up command to recreate the backend.

## 4. Establish the first administrator once

Ask the intended administrator to sign in through University Login as an ordinary OTR User. Have them open https://startrack.staging.camide.org.uk/backend/api/user/me in the same browser. Independently verify their StarTrack numeric id and email with them over a trusted channel. Never select a person solely by email or login order. Use these two values in the following command.

```sh
cambridge_stage exec -T db psql -X -U postgres -d starTrack \
  -v account='REPLACE_WITH_NUMERIC_STARTRACK_ID' -v email='REPLACE_WITH_CONFIRMED_EMAIL' \
  < scripts/first-cambridge-admin.sql
```

The command refuses a mismatch, disabled or local account, or a second bootstrap. Refresh the browser after success. Subsequent changes, including appointing another trusted administrator, use **User management** inside StarTrack. If an administrator already exists, contact them instead.

## 5. Verify access

- Every new member starts as an OTR User. An OTR Reviewer retains user access. Only administrators can change other users' roles and deactivate or reactivate accounts.
- GET /backend/api/reviewer/access returns 204 for reviewers and administrators and 403 for ordinary members. Import & Review is still paused.
- Confirm local password login and registration are unavailable. Check that a disabled member loses access on the next API request, even if still in the group.
- Entra group membership is checked at each sign-in. An existing session can last until ID token expiry, 30 minutes of inactivity, sign-out or server restart. For urgent removal deactivate the StarTrack account as well as removing group membership. Application logout leaves the University browser session independent.
- Maintain one backend instance for in-memory sessions. If rollback is necessary, keep the site closed and restore the previous matching revision and verified backup into a separate volume. Preserve existing data.

Microsoft references include [group claims](https://learn.microsoft.com/en-us/entra/identity/hybrid/connect/how-to-connect-fed-group-claims) and [ID token claims](https://learn.microsoft.com/en-us/entra/identity-platform/id-token-claims-reference).
