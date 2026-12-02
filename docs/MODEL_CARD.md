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

## Results by place (district / data source)

No retraining: these are the numbers already measured for the shipped model. Sources:
`MODEL_REPORT.md` = reference project `docs/MODEL_REPORT.md`; `report.json` = `app/src/main/assets/model/report.json`;
`data README` = reference project `ml/data/README.md`.

| Place | Data source | Used in training? | n | Classes | Metric | Value | Status |
|---|---|---|---|---|---|---|---|
| Gazipur, Sylhet/Dhaka (pooled) | RiceLeafDiseaseBD v3 (Gazipur) + BanglaRiceLeaf (BRRI Gazipur) + RiceLeafBD real-field (Sylhet/Dhaka), internal test split | Yes (other images from the same sources; test split held out) | 1,901 | 6 | Macro-F1, disease blend | 0.894 (0.893 with not-rice check on) | Measured (`MODEL_REPORT.md`; `report.json` `macroF1SixClassBase` / `WithGate`). Per-source split **not published**. |
| Savar | RiceLeafDisease-BD5 v2, external test | No for the disease model | 2,671 | 4 (no brown_spot, no leaf_smut) | Macro-F1, 4 classes | 0.371 | Measured (`MODEL_REPORT.md`; counts in `data README`) |
| Savar | RiceLeafDisease-BD5 v2, external test | No for the disease model | 2,671 | 4 | "High" tier: share of photos / accuracy | 36.5% / 37.7% | Measured (`MODEL_REPORT.md`, tier table) |
| Savar | RiceLeafDisease-BD5 v2, held-out gate test part | Yes for the not-rice gate only (train part 1,869) | 401 | rice vs not rice | Rice leaves wrongly rejected as "not rice" | 0% (0 of 401) | Measured (`report.json` `bd5GateOnly`; `MODEL_REPORT.md`) |
| Sirajganj + Pabna (combined; the dataset does not record which photo is from which) | Mendeley hx6f852hw4 "Rice Leaf Bacterial and Fungal Disease Dataset" (CC BY 4.0), 1,701 original photos, external test | No | 1,000 | 4 in scope (healthy, blast, brown_spot, sheath_blight) | Accuracy / macro-F1 (mean over the 4 true labels) | 0.287 / 0.397 (F1: healthy 0.869, blast 0.158, brown_spot 0.160, sheath_blight 0.401) | Measured 2 Dec 2026 (eval script + per-image CSV, independently recomputed). 482 of 1,000 predicted **tungro**. |
| Sirajganj + Pabna | same, in-scope photos | No | 1,000 | 4 | "High" tier: share of photos / accuracy | 66.7% / 28.2% | Measured. Medium 7.8%, "not sure" 13.7%, "not rice" 11.8%. |
| Sirajganj + Pabna | same, 4 diseases the model does not know (bacterial leaf blight, leaf scald, narrow brown leaf spot, rice hispa) | No | 701 | out of scope | Safe answer ("not sure" or "not rice") / confident wrong disease ("High") | 25.1% / 67.3% | Measured. Mostly named tungro (456 of 701); bacterial leaf blight ~90% "High". |

**Why Savar is low.** BD5 photos are detached leaves on white paper, shot indoors; every training photo is a field photo. That is a domain shift, and wrong answers go mostly to Blast and Sheath Blight. On BD5 only 36.5% of photos reach the "high" tier and 46.8% get "not sure", so the confidence tiers and the "আমি নিশ্চিত নই" answer hold back most of these weak predictions instead of showing them as confident results. Apart from Savar and Sirajganj + Pabna (below), we have no measured result for any other district.

**Sirajganj + Pabna is a serious failure.** On this external field set the model is right on only 28.7% of in-scope photos, and the confidence tiers do **not** protect users here: 66.7% of photos reach "high" with 28.2% accuracy, and 67.3% of photos of diseases the model does not know get a confident wrong name (mostly tungro). Until this is fixed (more diverse training data and an "unknown disease" check, tungro in particular), results outside the training sources must be treated as unreliable and the app must keep telling farmers to confirm with an officer / 16123. Evaluation: private Kaggle kernel, reference preprocessing (`ml/agroleaf_ml/preprocess.py`), model MD5 578108f0575c6ca65206bd04b48ab2c4, Android decision logic ported and checked against the 6 parity fixtures.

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
