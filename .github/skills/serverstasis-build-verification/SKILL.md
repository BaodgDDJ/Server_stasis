# ServerStasis Build Verification

Use this skill for ServerStasis builds, releases, CI verification, or work that spans multiple agents.

## Before changing files

1. Confirm the target branch, version, and repository remote.
2. Inspect both the local worktree and the GitHub branch/ref before assuming content is missing.
3. Record whether evidence comes from:
   - local filesystem;
   - a local Gradle/test report;
   - GitHub Actions;
   - a GitHub artifact or Release;
   - a real dedicated-server smoke test.
4. Do not report a build or Release as complete until the evidence matches the same commit.

## Build gate

Run the smallest complete verification command:

```bash
./gradlew clean build --no-daemon --stacktrace --console=plain
```

On Windows use `.\gradlew.bat`.

Verification is complete only when:

- compilation succeeds;
- JUnit tests pass;
- `verifyJar` passes;
- the Jar filename matches `serverstasis-<mod_version>.jar`;
- the expanded metadata contains the expected version and `environment="SERVER"`;
- required classes, logo, and language resources exist;
- a SHA-256 checksum is generated;
- two independent clean builds match when reproducibility is claimed.

Record the exact JDK, Gradle, NeoForge, Minecraft, command, commit, OS, and artifact hash.

## Permission and environment failures

If a tool is denied:

1. Retry the same operation at most once.
2. Do not bypass a sandbox, network restriction, cache restriction, or credential limitation with elevated privileges or alternate scripts.
3. Record the exact blocked path or operation.
4. Stop and require authorization or sandbox-policy review rather than claiming success.

If Gradle dependencies cannot be downloaded:

- do not delete or rewrite caches without approval;
- try the project Wrapper and existing cache once;
- verify whether the denial is network access or a cache lock;
- distinguish "build not attempted" from "build failed".

## Multi-agent handoff

Before ending a handoff, leave a self-contained state containing:

- owner and intended next step;
- target branch and expected commit range;
- files already changed;
- commands already run;
- exact pass/fail evidence;
- permissions or environment blocked;
- remaining tests and their risk level;
- no fabricated or assumed evidence.

Never infer that a remote commit was created by the current agent. Verify Git author, committer, branch, commit SHA, PR merge status, tag, Actions run, and Release separately.

## Release gate

Before tagging or publishing:

1. merge only after CI passes on Ubuntu and Windows;
2. verify that tag `v<version>` matches `gradle.properties` `mod_version`;
3. verify the Release points to the merged `main` commit;
4. upload the main Jar, Sources Jar, and checksum;
5. preserve build/test reports on failures;
6. document tests that remain manual.

Do not mark client login, disk/I/O failure, malformed TOML, real player event, coexistence with a production mod set, or client-side behavior as passed unless it was exercised in that environment.
