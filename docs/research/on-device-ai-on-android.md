# On-device AI on Android: kemas's note

Status: the generic exploration (the two kinds of job, YOLO11n vendor figures, COCO fixed class lists, Gemini Nano through AICore and ML Kit GenAI) moved to Kaji's models page on 8 Dec 2026: [Models so far](https://vanipy.com/kaji/models/) ([source note](https://github.com/irvan-putra/kaji/blob/main/docs/models-so-far.md)). Sources were checked 16 Nov 2026; no measurements were made on any phone. This file keeps kemas's test plan.

## kemas's position, unchanged

Any cloud fallback in an app should be an explicit opt-in, off by default.

## To test, unchanged

Latency and memory of candidate models at 320 and 640 px on a mid-range phone, and whether a detector plus rules is enough.
