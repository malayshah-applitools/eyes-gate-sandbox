# jenkins-eyes

Selenium + JUnit visual tests (Applitools Eyes **Selenium SDK**) run by Jenkins through the [Applitools Jenkins plugin](https://github.com/applitools/eyes-jenkins-plugin). The plugin reports Eyes results on GitHub pull requests as checks, and merges a pull request's Eyes baselines into its target branch when it merges.

This module is for one question: **what happens when two pull requests change the same Eyes baseline?**

## How it works

| Part | What it does |
| --- | --- |
| [`site/login.html`](site/login.html) | The "app": a static copy of the Swag Labs login page. Pull requests change it. |
| [`LoginPageTest`](src/test/java/testinfra/tests/LoginPageTest.java) | Three tests, each its own baseline: **whole page**, **header** (the logo), **footer** (the credentials box). |
| [`EyesExtension`](src/test/java/testinfra/framework/EyesExtension.java) | A Chrome and an Eyes session per test. The key, batch and Eyes branch come from the `APPLITOOLS_*` variables the plugin sets. Inside the plugin (`APPLITOOLS_JENKINS_MANAGED`), a test doesn't fail on visual differences: the plugin judges them, and the pull request check is the gate. Run locally, a test fails on differences. |
| [`EyesResults`](src/test/java/testinfra/framework/EyesResults.java) | Waits for every result at the end of the run, and prints them with the batch link. |
| [`Jenkinsfile`](Jenkinsfile) | `applitools(expectApps: ['Swag Labs (Selenium Jenkins)']) { ../mvnw test }` |

## Run it locally

Requires JDK 21 or later and Chrome.

```bash
cd jenkins-eyes
export APPLITOOLS_API_KEY=...            # your Eyes run key
export APPLITOOLS_BRANCH=$USER/local     # keeps local baselines off the branches the trial uses
../mvnw test                             # first run: 3 new baselines; change site/login.html, run again: differences fail the tests
```

## Set up Jenkins

Follow the plugin's [setup guide](https://github.com/applitools/eyes-jenkins-plugin/blob/main/docs/SETUP.md), with these values:

| Setting | Value |
| --- | --- |
| Jenkins | 2.568.3 or newer. On a laptop: `java -jar jenkins.war --httpPort=8080`, with webhooks relayed through [smee.io](https://smee.io) (setup guide, "Local Jenkins: webhook relay") |
| Plugins | GitHub Branch Source, GitHub Checks, Pipeline, then `applitools-jenkins.hpi` from the plugin's Releases page |
| GitHub App | on this repository, webhook URL = the smee channel |
| Credentials | `github-app`, `github-webhook-secret`, `applitools-api-key` (run key), `applitools-read-api-key`, `applitools-merge-api-key` (a **merge** key, made for a team and a user) |
| Job | Multibranch Pipeline, GitHub source with the App, **Script Path** `jenkins-eyes/Jenkinsfile` |
| Base branch | `selenium-eyes-jenkins`: pull requests start from it and merge into it |
| Branch protection | on `selenium-eyes-jenkins`, require **Applitools / Visual tests** |

Then **Manage Jenkins → Applitools setup → Run checks**.

## The trial: two pull requests, one baseline

1. **Smoke test.** Build `selenium-eyes-jenkins` once (it creates the baselines). Open a pull request with a small change to `site/login.html`. In Eyes, its tests must be on branch `<owner>/<repo>/<pr branch>`, not `default`. Accept the change; **Applitools / Visual tests** turns green within a minute. Merge; **Applitools / Baseline merge** says "Baselines merged".
2. **Two pull requests from the same commit of `selenium-eyes-jenkins`:**
   - **header**: change the logo, `site/login.html` line 14
   - **footer**: change the credentials box, `site/login.html` lines 30 and 31

   Git merges both cleanly: the lines are far apart. Any conflict comes from Eyes.
3. **Path A, merge the second without updating it.** Accept both in Eyes. Merge **header**. Merge **footer**. Expect **Applitools / Baseline merge** to fail on **whole page**, the one test both changed. Resolve it in Eyes under **Compare & merge branches**, then see whether the check updates by itself, and what the next build of `selenium-eyes-jenkins` shows.
4. **Path B, with "Require branches to be up to date" on.** Repeat with two new pull requests. After **header** merges, update **footer** from `selenium-eyes-jenkins`, let it re-run, accept, merge.

At each step, write down the checks' names and text, the `[Applitools]` lines in the Jenkins log, what Eyes shows, and the next base build's result.
