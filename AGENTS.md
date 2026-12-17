# Working on SteadyTouch

Read [status](docs/06-status.md) before choosing work. The old SteadyTouch-build-plan.md is historical context. These guides own the current plan.

| When changing | Read first |
|---|---|
| Scope, competitor claims, sequencing | [Product decisions](docs/01-product.md) |
| Module boundaries, IME lifecycle, layout, recovery | [App and backend](docs/02-architecture.md) |
| Calibration, ranking, repeats, motion, adaptation | [Model](docs/03-model.md) |
| Editor handling, storage, recording, permissions | [Privacy](docs/04-privacy.md) |
| Experimental decoding, Engine Lab, synthetic training | [V3 workflow](docs/09-v3-workflow.md) |
| Tests, emulator, human studies, release | [Validation](docs/05-validation.md) |

Keep the decoder runnable on the JVM. Keep real editor contents, keystrokes and motion traces out of files, logs and telemetry. Use fictional prompts for fixtures. A correction must have a safe recovery path. Prefer a literal tap when intent is ambiguous. Never infer a medical condition.

After changes run the relevant tests in the validation guide. Record actual device, failures and missing evidence in status. Keep claims about experiments separate from shipped behavior.
