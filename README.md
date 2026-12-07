# eyes-gate-sandbox

A test bed for [applitools/eyes-github-action](https://github.com/applitools/eyes-github-action), the GitHub Action that makes Eyes visual review a pull request merge gate.

- **Tests:** `jenkins-eyes/`, Selenium + JUnit with the Eyes Selenium SDK: one static login page and three tests (whole page, header, footer), each its own baseline. It's the same module used to trial the Applitools Jenkins plugin, so results can be compared one to one.
- **Workflows** (`.github/workflows/`), as in the action's README, pinned to the commit under test:
  - `visual.yml`: runs the tests and posts **Applitools / Visual tests** and **Applitools / Design review**.
  - `refresh.yml`: updates the checks after a review in Eyes.
  - `merge.yml`: merges a merged PR's Eyes baselines into `main`.
  - `doctor.yml`: checks the setup.

Run the tests locally:

```bash
cd jenkins-eyes
export APPLITOOLS_API_KEY=...            # your run key
export APPLITOOLS_BRANCH=$USER/local     # keeps local baselines off the branches the PRs use
../mvnw -B test
```

QA: R2, a pull request with no visual change.
