# Making a release

GitHub builds, signs and publishes everything. All you do is change a number and push a tag.

## Set up a new repository

Every version must be signed with the same key, or devices refuse the update. GitHub needs that key.

1. On GitHub, open **Settings**, then **Environments**, and create one called `release`.
2. In it, add a secret called `SIGNING_KEY`. This command copies its value to your clipboard:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\tools\android\signing\untamed.keystore")) | Set-Clipboard
   ```

3. Add a second one called `SIGNING_PASSWORD`:

   ```powershell
   Get-Content tools\android\signing\password.txt -Raw | Set-Clipboard
   ```

A private repository on GitHub's free plan doesn't have environments. In that case, put both under **Settings**, **Secrets and variables**, **Actions**.

Only the signing job can read them, and it stops if the key has changed. **Keep your own copy of `tools/android/signing` somewhere safe.** GitHub never shows a secret again, and without the key nobody can update the app.

Also in **Settings**:

- **Advanced Security:** turn on **Private vulnerability reporting**, which `SECURITY.md` relies on. It's only available on public repositories.
- **Pages:** under **Source**, choose **GitHub Actions**. The website goes up the next time something in `site` changes, or when you start **Website** under **Actions**.
- **Rules:** protect `main`, so changes can only go in once the CI checks pass.

If you've made your own copy of this project, you'll have your own key. Put its fingerprint in `scripts/sign.sh`.

## Do a trial run first

On GitHub, open **Actions**, choose **Release**, then **Run workflow**. This builds and signs the app without publishing. When it finishes, the app is at the bottom of that run's page. Install it on a real device and play.

The first run takes much longer than later ones, because GitHub has to build the compiler that goes inside the app. It keeps that for next time.

## Release

1. Change the version in `VERSION`. That's the only place it's written. Android's own number comes from it, so 1.2.3 becomes 10203.
2. In `CHANGELOG.md`, rename the "Not released yet" section to the same version. It becomes the release notes.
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

- **The compiler** is rebuilt when `build-toolchain.ps1` or `setup-android.ps1` changes, or when GitHub has deleted its copy, which it does after a week without a build.
- **Dependabot** suggests updates to the workflows once a month. Merge them when the checks pass.
- **On a private repository,** builds use up a [monthly allowance](https://docs.github.com/en/billing/concepts/product-billing/github-actions), and the machines are slower. On a public one they're free.
