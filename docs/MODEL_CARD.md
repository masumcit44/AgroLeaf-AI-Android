# Model card: `agroleaf.onnx` (v2-blend-p2-p3-scratch-gate)

Owner: ML lead (APP-ML-004). Every number below comes from `app/src/main/assets/model/report.json` or the reference project's model report. **Each number states its test set.** Do not quote a number without its test set.

## What it is

- **Task:** screen one photo of a rice leaf. The model outputs 7 classes: `healthy`, `blast`, `brown_spot`, `leaf_smut`, `tungro`, `sheath_blight` and `not_rice`.
- **Architecture:** a per-class weighted blend of MobileNetV3-Large-CAM (4.21M parameters) and RegNetY-400MF (3.91M), plus an 80k-parameter rice/not-rice gate, all in one ONNX graph (opset 17).
- **Training:** **from scratch** (`pretrained=False`) in PyTorch + timm on Kaggle. The model, thresholds and calibration were chosen on validation data only; the test sets were scored once.
- **File:** 16.6 MB (16,637,529 bytes). Weights are stored in FP16 and computed in FP32.
- **Input:** RGB 224×224, NCHW.
  1. Resize the shorter side to 256 (Pillow bilinear with antialiasing).
  2. Centre-crop 224.
  3. Normalise with ImageNet mean/std.
- **Outputs:**
  - `logits` [N,7]: calibrated log-probabilities (temperature 0.9102 is already inside the graph).
  - `cam` [N,7,7,7]: class activation maps.
- **Runs:** on the phone with ONNX Runtime Android. It works offline, and photos never leave the device.
- **Origin:** the team's own earlier web project; the file is reused unchanged in this Build Phase (decision of 2 Dec 2026). A retrained model may replace it later.

## Data

Unified Bangladesh rice-leaf dataset (build v2):

| Split | Images |
|---|---|
| Train | 8,863 |
| Validation | 1,902 |
| Internal test | 1,901 |

- **Sources:** RiceLeafDiseaseBD v3, BanglaRiceLeaf and RiceLeafBD real-field photos.
- **Licences:** CC BY 4.0, and CC0 for BanglaRiceLeaf.
- **Cleaning:** duplicates removed (SHA-256 plus perceptual hash), and the split is group-aware.
- **External test only:** BD5 (Savar; detached leaves photographed on white paper).
- **Not-rice data:** PlantDoc and a COCO-2017 subset.

## Results (labelled)

| Metric | Value | Test set | n |
|---|---|---|---|
| Macro-F1, 6 rice classes (not-rice check on) | 0.893 | internal test, rice photos | 1,901 |
| Macro-F1, 7 classes incl. not-rice | 0.875 | internal test + not-rice photos | 3,390 |
| Accuracy, 7 classes | 90.5% | internal test + not-rice photos | 3,390 |
| Not-rice photos rejected | 90.6% | PlantDoc + COCO test part | 1,489 |
| Rice photos wrongly rejected | 0.42% | internal test | 1,901 |
| Calibration error (ECE), before → after temperature | 0.030 → 0.021 | internal test | — |
| Macro-F1, 6 classes, on photos of a screen | ≈ 0.65 | simulated screen re-photos | — |
| Macro-F1, 4 classes, external | 0.37 | BD5 (leaves on white paper) | — |

## Confidence tiers (internal test)

| Tier | Share of photos | Accuracy in tier |
|---|---|---|
| High | 92.5% | 94.4% |
| Medium (top two shown, user asked to retake) | 2.8% | 49.1% |
| Low ("আমি নিশ্চিত নই") | 4.7% | 43.8% |

## Known limits

- **Photos unlike field photos are unreliable.** Leaves on paper score BD5 macro-F1 0.37, and photos of a screen score about 0.65.
- **Leaf Smut** comes from a single data source and is most often confused with Brown Spot.
- **About 1 in 4 other-crop leaves pass the not-rice gate.** The colour-based abstention in the app is the second line of defence.
- **It is a screening aid, not a diagnosis.** The app never gives pesticide names or doses, and shows the 16123 helpline on every result.
