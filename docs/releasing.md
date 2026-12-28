# Making a release

GitHub builds, signs and publishes everything. You change a number and push a tag.

## Once, when the repository is new

Every version must be signed with the same key, or devices refuse the update. GitHub needs that key.

1. On GitHub, open **Settings**, then **Environments**, and make one called `release`.
2. In it, add a secret called `SIGNING_KEY`. This puts its value on your clipboard:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\tools\android\signing\untamed.keystore")) | Set-Clipboard
   ```

3. Add a second one called `SIGNING_PASSWORD`:

   ```powershell
   Get-Content tools\android\signing\password.txt -Raw | Set-Clipboard
   ```

A private repository on GitHub's free plan has no environments. There, put both under **Settings**, **Secrets and variables**, **Actions**.

Only the job that signs can read them, and it stops if the key is another one than before. **Keep your own copy of `tools/android/signing` somewhere safe.** GitHub never shows a secret again, and without the key nobody can update.

Also in **Settings**:

- **Advanced Security:** turn on **Private vulnerability reporting**, which `SECURITY.md` relies on. It is only offered on public repositories.
- **Rules:** protect `main`, so that changes need the CI checks to pass.

If you made your own copy of this project, you have your own key. Put its fingerprint in `scripts/sign.sh`.

## Rehearse first

On GitHub, open **Actions**, choose **Release**, then **Run workflow**. This builds and signs the app without publishing. When it finishes, the app is at the bottom of that run's page. Install it on a real device and play.

The first run takes much longer than later ones, because GitHub builds the compiler inside the app. It keeps that for later.

## Release

1. In `VERSION`, change the version. It is written nowhere else. Android's own number comes from it: 1.2.3 becomes 10203.
2. In `CHANGELOG.md`, add a section headed `## ` and the same version. It becomes the release notes.
3. Commit, tag and push both. The tag is the version with a `v` in front:

   ```sh
   git commit -am "🔼 🧠 Release 1.0.1"
   git tag v1.0.1
   git push origin main v1.0.1
   ```

When the **Release** workflow finishes, the app is on the Releases page, and the links in the README point to it. **If any check or build fails, nothing is published.** Fix it, then move the tag:

```sh
git tag -f v1.0.1
git push -f origin v1.0.1
```

Never move the tag of a version that has been published. Release a new one instead.

## Upkeep

- **The compiler** is made again when `build-toolchain.ps1` or `setup-android.ps1` changes, or when GitHub has thrown its copy away. That happens after a week without a build.
- **Dependabot** suggests updates to the workflows once a month. Merge them when the checks pass.
- **On a private repository,** builds use up a [monthly allowance](https://docs.github.com/en/billing/concepts/product-billing/github-actions), and the machines are slower. On a public one they are free.
