# ServerStasis Risk and Handoff Management

## Risk ownership

Every change must identify an owner, reviewer, affected behavior, severity, detection method, rollback, and remaining uncertainty.

| Risk type | Required gate |
|---|---|
| Build or dependency change | Clean build on Ubuntu and Windows; `verifyJar`; checksum |
| State-machine change | Deterministic JUnit coverage plus real server smoke |
| Event or lifecycle change | Real server start/stop and freeze/resume smoke |
| Configuration change | Valid reload plus malformed/missing config tests |
| Release or version change | Tag matches `mod_version`; merged commit; artifacts and Release |
| Production compatibility | Dedicated production-like mod set and real client validation |

## Communication protocol

Use one handoff block for every multi-agent transition:

```text
Owner:
Branch:
Version:
Commit:
Goal:
Completed evidence:
Failed or blocked operations:
Remaining actions:
Unverified risks:
Rollback point:
Next owner:
```

Do not summarize a failed or blocked operation as success. State the exact denial and distinguish:

- not attempted;
- attempted and failed;
- passed locally;
- passed in CI;
- passed in a dedicated server;
- passed with a real client or production mod set.

## Stop conditions

Stop and require explicit authorization or review when:

- a permission system denies file, network, credential, Git, or Gradle access;
- two independent evidence sources disagree;
- a commit or branch cannot be matched to the tested commit;
- the tag or `mod_version` is inconsistent;
- a Jar cannot be verified;
- tests or CI are failing;
- a real-client or production-compatibility check remains explicitly required.

## Evidence retention

Retain for each release:

- merged commit SHA;
- Actions run URL;
- Ubuntu and Windows job results;
- test report;
- Jar and Sources Jar hashes;
- dedicated-server smoke log or a summary with environment and date;
- unresolved manual tests.
