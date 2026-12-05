# Use of AI tools

This file records how AI tools were used in this project, so the work can be assessed fairly.

## AI tools used for this milestone snapshot

Two AI tools were used for this milestone:

- **ChatGPT** (OpenAI) assisted the student with planning the milestone and with reviewing the instructions
  that the student gave to Claude Code.
- **Claude Code**, Anthropic's coding assistant running the model **Claude Opus 5.5**, was used for the
  implementation described below.

This repository was prepared on 5 December 2026. The student set the milestone scope and the rules for the
work, and reviewed the changes, test results and documents before publishing. Claude Code:

- inspected the history of the full project and found no commit that matches the milestone scope
  (see [README.md](README.md#how-this-snapshot-was-made));
- copied the full project at commit `ae408a7` without its history, and removed or disabled the features
  outside the milestone, which are listed in [ROADMAP.md](ROADMAP.md);
- wrote the milestone demo data (`navigator/service/demo.py`) and the demo QR and barcode labels, updated
  the tests, and wrote README.md, ROADMAP.md, navigator/README.md, this file and the demonstration script;
- fixed a SafeStitch bug in which a second user could continue another user's unfinished inspection, and
  added a regression test for it (`DraftOwnershipTest`);
- built both apps, ran the unit, service and device tests, and checked the apps on an Android emulator.

No other AI tool was used for this milestone.

The commit that publishes this snapshot is made from the student's own GitHub account. Its message ends with
`Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`, because Claude Code prepared the changes. No AI
account, bot or GitHub App was given access to this repository for this work.

## AI use in the full project's history

The full project ([SafeStitch-project](https://github.com/arafathaquebiswas/SafeStitch-project)) records
earlier AI assistance in its commits. That history was not changed:

| Commit | Date | Record of AI use |
|---|---|---|
| `bb86d53` | 9 Nov 2026 | "Initial commit: SafeStitch native Android inspection app". Ends with `Co-Authored-By: Claude Opus 5.5`. |
| `65c2e82`, `bd02923`, `0313af9` | 15 Nov 2026 | Named "Agent host session … checkpoint" and "turn 1", which shows they were recorded during an AI coding-agent session. |
| `10156aa` | 1 Dec 2026 | Checkpoint of the Campus Navigator before the AI features were removed. Ends with `Co-Authored-By: Claude Opus 5.5`. |

## AI inside the apps

Neither milestone app contains an AI feature or connects to an AI service. An earlier version of the full
project had AI features based on Google Gemini. They were removed on 1 December 2026, and the state before
the removal is kept under the tag `checkpoint/before-gemini-removal` in the full project.
