# Working with PhysicsAI on GitHub

The repository is [Hey-cloud/PhysicsAI](https://github.com/Hey-cloud/PhysicsAI). The default branch is `main`. **Anyone can read this repository, including older commits.** A commit saves a local version. A push sends commits to GitHub. Git does not back up the app's private journal or your Android signing keys.

## Before making changes

On the development PC, open PowerShell in C:\PhysicsAi. Keep the existing working copy. On a new computer, clone the repository once, then follow the [build instructions](BUILD_INSTRUCTIONS.md). A new clone needs a GitHub no-reply email under Git settings, JDK 17 and SDK 35. [local.properties.example](local.properties.example) illustrates the optional local SDK setting. The app needs no API key or account.

```powershell
git status --short --branch
git remote -v
git pull --ff-only origin main
```

If you see changes you do not recognize or a pull conflict, preserve them and review before proceeding. Never force a push or reset away local changes.

## Save and publish an approved update

1. Build and test using [TESTING.md](TESTING.md). Keep generated files, personal records, datasets, device screenshots and signing materials out of the repository. Only the two reviewed synthetic JSON examples and exported Room schemas are allowed by default. Do not override ignore rules to include real data.
2. Review `git status --short` and `git diff`. Stage named files only, for example `git add -- README.md`. Review `git diff --cached` and `git diff --cached --check`. Commit with a meaningful description.
3. Run the check below. It requires a clean main branch and Gitleaks 8.30.1, available locally under the ignored tools folder or on PATH. It checks filenames and author addresses and scans the main history with redaction, including merge diffs. Scanning can miss sensitive information. Review the actual changes as well.
4. When publication is authorized, run the second command. It checks the repository ID, public visibility, default branch and HTTPS URLs. It sends only main without force or tags and compares the remote commit with the local one.

```powershell
.\tools\verify-repository.ps1
.\tools\verify-repository.ps1 -Push
```

The script runs on demand. Ordinary Git commands do not invoke it automatically. If sign-in expires, use GitHub CLI's official browser flow with `gh auth login --hostname github.com --git-protocol https --web`. Enter device codes only at GitHub. Keep passwords, tokens and keys out of scripts, repository URLs, logs and chat.

## History and recovery

The first publication retains the original project versions with the developer's no-reply identity. The original local reference is `refs/local-backups/before-github` on the development PC only. It contains private author metadata. **Never push it or use a mirror push.** The GitHub README has its own preserved root commit. Use `git log --graph --oneline main` to see the combined history.

To inspect a prior version without touching your current files, use `git show` with a commit ID. Prefer a reviewed revert commit to rewriting shared history. If a secret is discovered, stop the upload. If it was exposed, revoke or rotate it through the issuing service before coordinating cleanup. Deleting a current file alone leaves earlier versions accessible.
