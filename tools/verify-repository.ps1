# Default is a read-only local check. -Push sends only main to the approved public repository.
[CmdletBinding()]
param([switch]$Push)

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

function Invoke-ProjectGit {
    & git @args
    if ($LASTEXITCODE -ne 0) { throw 'Git command failed.' }
}

if ((Invoke-ProjectGit branch --show-current) -ne 'main') { throw 'Switch to main before checking publication.' }
if (Invoke-ProjectGit status --porcelain) { throw 'Review and commit your changes first.' }
if (Invoke-ProjectGit ls-files -ci --exclude-standard) { throw 'A tracked path matches a private ignore rule.' }

# Check old versions too. Never scan or push local backup references, ignored files or keys.
$paths = Invoke-ProjectGit log main --diff-merges=first-parent --format= --name-only | Where-Object { $_ } | Sort-Object -Unique
$missing = Invoke-ProjectGit ls-tree -r --name-only main | Where-Object { $_ -notin $paths }
if ($missing) { throw 'A file is missing from the history check.' }
$ignored = $paths | git check-ignore --no-index --stdin
if ($LASTEXITCODE -gt 1 -or $ignored) { throw 'Private paths detected in main history, or ignore checks failed.' }
$addresses = Invoke-ProjectGit log main '--format=%ae%n%ce' | Sort-Object -Unique
if ($addresses | Where-Object { $_ -ne 'noreply@github.com' -and $_ -notmatch '^[a-zA-Z0-9+._-]+@users\.noreply\.github\.com$' }) {
    throw 'Check commit identity privacy. Use the no-reply address from GitHub settings.'
}

$scanner = '.tools\gitleaks8301\gitleaks.exe'
if (!(Test-Path -LiteralPath $scanner)) { $scanner = (Get-Command gitleaks -ErrorAction Stop).Source }
& $scanner git '--log-opts=--diff-merges=first-parent main' --redact=100 --no-banner .
if ($LASTEXITCODE -ne 0) { throw 'Secret scan failed. Review locally before publishing.' }

$tip = Invoke-ProjectGit rev-parse refs/heads/main
Write-Output "Checked $($paths.Count) historical paths on main at $tip."
if (!$Push) { return }

$slug = 'Hey-cloud/PhysicsAI'
$url = "https://github.com/$slug.git"
if ((Invoke-ProjectGit remote get-url origin) -ne $url -or
    ((Invoke-ProjectGit remote get-url --push --all origin) -join '|') -ne $url) {
    throw 'Unexpected origin. Confirm both fetch and push URLs.'
}
$remote = Invoke-RestMethod -Uri "https://api.github.com/repos/$slug" -Headers @{Accept='application/vnd.github+json'}
if ($remote.id -ne 1501391884 -or $remote.full_name -ne $slug -or $remote.private -ne $false -or
    $remote.visibility -ne 'public' -or $remote.default_branch -ne 'main' -or $remote.archived) {
    throw 'Review the destination, visibility and default branch before continuing.'
}
if ((Invoke-ProjectGit rev-parse refs/heads/main) -ne $tip) { throw 'Branch changed during checks. Rerun.' }
Invoke-ProjectGit -c push.followTags=false push --set-upstream origin refs/heads/main:refs/heads/main
$published = Invoke-ProjectGit ls-remote --exit-code origin refs/heads/main
if (($published -split '\s+')[0] -ne $tip) { throw 'Published commit did not match local main.' }
Write-Output "Verified public main at $tip."
