# Changelog and releases

All work is committed straight to `master`; there are no release or feature
branches. A release is an annotated `x.y.z` tag on a `Release <x.y.z>`
commit in `master`.

`.github/workflows/docker-publish.yml` builds the Docker image and pushes it
to Docker Hub as `<DOCKERHUB_USERNAME>/car-survey-tg-bot`:

- every push to `master` → tags `latest` and the commit's short SHA;
- every pushed `x.y.z` tag → tag `x.y.z` (and the commit's short SHA).

So `latest` follows `master`, and `x.y.z` is the released version. No
GitHub release is created automatically.

## Changelog

`CHANGELOG.md` is seeded from git by `./update-changelog-from-git.sh`: it
inserts a `# X.X.X (<date>)` heading on top with one `- ` bullet per commit
subject since the last version in the file (or for the whole history, if
the file doesn't exist yet). `X.X.X` is replaced with the real version when
releasing.

### Tidying up the changelog

Edit only the section for commits since the last tagged release
(`git tag -l`) — typically the topmost, still-unreleased `# X.X.X` heading.
For each entry in that section:

- Drop entries of no interest to the bot's users (group members and
  admins using it in Telegram) or to the people deploying it: routine
  `README`/`AGENTS.md` touch-ups, internal CI/build-tooling churn, typo
  fixes, reverted or rolled-back intermediate steps, and other commits that
  don't change the bot's behavior or how it is deployed.
- Refactors and source-tree reorganizations (moving files, renaming
  classes, splitting handlers) are not interesting on their own — drop
  them, unless they visibly change the bot's behavior; then describe that
  change instead.
- Rephrase entries that describe an implementation step (a class name like
  `SetupHandler`/`UpdateRouter`, a file path) into a plain description of
  the resulting user-visible capability.
- Consolidate a run of incremental commits that build up one feature (e.g.
  several commits adding the Russian and English languages) into a single
  bullet describing the feature's end state.
- Multiple commits touching the same part of the bot (`/setup`, roll
  calls, the admin panel, statistics) collapse into one bullet naming that
  part once.
- Deployment changes stay, briefly: new or renamed environment variables,
  database migrations that matter to operators, Docker image changes.
- Keep bug fixes, new features, new commands, new deployment options (e.g.
  the Docker image) — these are what readers look for. Still aim to leave
  only what matters most: fold minor entries (small wording tweaks) into a
  closely related bullet.

Preserve the formatting: one heading per release (`# <x.y.z> (<date>)`,
`# X.X.X (<date>)` while unreleased), one `- ` bullet per entry, in English.
Do not touch already-released sections.

Order entries in three groups: new features, then changes to existing
behavior (including docs/process changes), then bug fixes. Within a group,
keep the original newest-first order.

## Making a release

1. Start from an up-to-date `master` with fresh tags and a clean tree:
   `git checkout master && git pull && git fetch --tags --force origin`
   (a tag may have been moved or created on GitHub).
2. Run `./update-changelog-from-git.sh`.
3. Tidy up the new section (see above).
4. Pick the version: only bug fixes → patch (`0.1.0` → `0.1.1`); anything
   new → minor (`0.1.0` → `0.2.0`). Replace `X.X.X` in the heading with it.
   **Stop here**: show the user the tidied section with the version and wait
   for their approval — they may reword, drop or merge entries. Don't commit,
   tag or push before that.
5. Commit the changelog in `master` as `Release <x.y.z>`:

   ```bash
   git add CHANGELOG.md                # needed for the first release, when the file is new
   git commit -m "Release <x.y.z>"
   ```

6. Create an annotated tag on that commit whose message is the version
   followed by that release's changelog bullets, and push the branch and
   the tag:

   ```bash
   git tag -a <x.y.z> -F <message-file>
   git push origin master <x.y.z>
   ```

   This starts two image builds: `latest` from the push to `master` and
   `<x.y.z>` from the tag. Check that both finished in GitHub → Actions.
