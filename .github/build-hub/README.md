# Nexus Minecraft Build Hub

The Build Hub is a manually started, temporary build dashboard hosted on a GitHub Actions runner and exposed through a Cloudflare Quick Tunnel.

## One-time setup

1. Open Repository → Settings → Secrets and variables → Actions.
2. Add a repository secret named NEXUS_DASHBOARD_PASSWORD.
3. Open Actions → Nexus Minecraft Build Hub → Run workflow.
4. Choose a session duration from 1 to 300 minutes.
5. Open the temporary URL in the workflow summary and authenticate with the secret value.

## Mega Refresh

The authenticated dashboard includes a **Mega Refresh** tab. It fetches the latest commit from the branch already checked out by the workflow, compares it with the current workspace, and hard-resets tracked files to that branch tip without restarting the Build Hub workflow.

- New, modified, and deleted tracked files are synchronized.
- The response reports total changed files and separate added/modified/deleted counts, plus the branch and resulting commit.
- The detected project catalog is rescanned immediately after synchronization.
- Refresh is blocked while a build is starting or running; a build is likewise blocked while refresh is running.
- The browser cannot supply a branch, command, or filesystem path. The endpoint uses only the validated current checkout branch and the existing Git remote credentials.
- Static assets and build scripts are read from disk on subsequent requests/builds. A running Python process cannot replace its already-loaded server code in-place; changes to `.github/build-hub/server.py` are synchronized to disk but require a new dashboard process to become active.

## Runtime and security

- The workflow is triggered only by workflow_dispatch; commits do not start it.
- Dashboard files, runtime helpers, logs, Python environment, and artifacts are stored below .github/build-hub/.
- The dashboard exposes only its HTTP application through the tunnel.
- Sessions use HttpOnly, Secure, SameSite=Strict cookies, CSRF tokens, scrypt password verification, login throttling, and WebSocket origin checks.
- Build requests use a fixed project catalog. The UI cannot submit arbitrary shell commands or arbitrary filesystem paths.
- Build processes have a bounded timeout. The runner is ephemeral and the workflow has a 360-minute hard timeout.
- Cloudflare Quick Tunnel URLs are temporary and public; application password authentication is mandatory.

## Monster Villager

Monster Villager is now a real, committed standalone Gradle project under Java/MonsterVillager. Its Java sources, Gradle files, Forge metadata, recipes, advancements, language files, item models and resource generators are checked into the repository. The original 239 KB generation workflow is retained as a historical backup at .github/scripts/legacy-monster-villager-build.yml; it is no longer needed to reconstruct the source tree.

The Build Hub generates the project's textures and Field Manual artwork, then runs Gradle directly inside Java/MonsterVillager. Target: Minecraft 1.20.1, Forge 47.4.0, Java 17, Gradle 8.8.

## The Watcher

On branches containing Java/TheWatcher, the dashboard builds that project's existing Gradle project. The Watcher implementation files are not changed by the Monster Villager source migration.

## Bedrock packs

Folders are offered only when a valid manifest.json is present. The tool validates manifest/module UUIDs and packages the pack as .mcpack. This is validation and packaging, not a claim of a universal Bedrock compiler.

## Artifacts

Build outputs are accumulated under .github/build-hub/artifacts/ and uploaded at the end of the session with 14-day retention.
