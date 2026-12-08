# Small speech and pose model sizes: kemas's note

Status: the size table (faster-whisper base, onnx-community whisper-tiny, YOLOv8n-pose) and parameter counts moved to Kaji's models page on 8 Dec 2026: [Models so far](https://vanipy.com/kaji/models/) ([source note](https://github.com/irvan-putra/kaji/blob/main/docs/models-so-far.md)). Sizes were re-read 16 Nov 2026 (YOLO figure measured 26 Oct 2026, not re-measured). This file keeps the kemas/naga-specific context.

## Where these models are used here

The demo repo's code defaults were `--model base` for the voice demo, `yolov8n-pose.pt` for the Python counter, and `onnx-community/whisper-tiny` with `device: 'wasm'` in the browser demo (https://github.com/irvan-putra/naga), as of 16 Nov 2026. Configured routes, not a performance test.

## What the sizes do not say, unchanged

- Download size is not memory use and not speed. Neither was measured here.
- Whether a given model runs well on a particular phone was not tested.
- The browser demo's pose model was a different one (MediaPipe pose landmarker, lite). The lite model's size was a label on the demo page, not measured here.
