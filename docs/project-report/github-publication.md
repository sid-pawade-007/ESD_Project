# Publish the Academic ERP source

**MT2026097 · Academic ERP · Employee View Salary History**

The prepared repository is `submission/MT2026097_ESD_GitHub_Source/` in the original project folder. It is a separate local Git repository on branch `main`. Its 102 staged paths are byte-identical to the Phase 13 software ZIP, including the source and tests, setup documentation, SQL scripts, wrapper, npm lockfile, fonts, license and standalone database design PDF. The report draft and capture workspace stay in the original project. The source copy starts with an empty history and no remote.

The staged text and PDF scan found no recognized credential signatures or unexpected personal email addresses. The example environment file has blank credential and administrator allowlist fields. The source copy excludes actual environment configuration, live email mappings, database dumps, dependency folders, build artifacts and local logs.

## 1. Review and commit the staged files locally

Run from the original project root.

```bash
cd submission/MT2026097_ESD_GitHub_Source
git status --short
git diff --cached --stat
git diff --name-only
git ls-files --others --exclude-standard
git ls-files -- '.env*'
```

The unstaged and untracked checks should be empty. The staged environment file list should show only `.env.example`. Use the reviewed staged files for the initial commit. If files changed after staging, review them and repeat the privacy check before adding them.

In GitHub **Settings → Emails**, copy your GitHub-provided `noreply` email address. Replace the placeholder below with that address in your own terminal. This sets the author identity for this repository only. [GitHub guide to commit email](https://docs.github.com/en/account-and-profile/how-tos/email-preferences/setting-your-commit-email-address)

```bash
git config --local user.name "Siddhesh Pawade"
git config --local user.email "YOUR_GITHUB_NOREPLY_ADDRESS"
git commit -m "Publish MT2026097 Academic ERP project"
```

## 2. Create the destination repository on GitHub

1. Sign in to GitHub and select **New repository**.
2. Choose its owner, name and visibility. Follow the course access instructions. If you choose a private repository, grant your evaluator the required access before submission.
3. Create an empty repository. Leave GitHub's README, license and `.gitignore` initialization options unset, since the source copy already contains the project files.
4. Copy the new repository's **HTTPS** remote URL from its setup page. [GitHub guide to uploading existing local source](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github)

## 3. Publish when you are ready

Run these commands yourself from the prepared source repository after reviewing its contents and the destination. Use your normal GitHub command-line authentication. With GitHub CLI installed, `gh auth login` offers browser sign-in for Git over HTTPS. Keep authentication in your local credential store. [GitHub command-line authentication](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/about-authentication-to-github)

```bash
read -r -p "GitHub HTTPS remote URL: " repo_url
git remote add origin "$repo_url"
git remote get-url origin
git push -u origin main
```

Open the repository page and check that `main` displays the README, backend, frontend, database scripts and documentation. Check the repository from the evaluator's perspective if it is private. For the project report, provide the **browser URL of the repository page**, with the repository owner and name and without a trailing `.git`. The report can then hyperlink to that real URL and be regenerated. [GitHub guide to setting remotes](https://docs.github.com/en/get-started/git-basics/managing-remote-repositories)
