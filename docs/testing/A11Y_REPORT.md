# APP-A11Y-001 Accessibility and Bangla UX review

Reviewed the Compose destinations and shared UI under `app/src/main/java/org/agroleaf/app/ui`.
Text uses Material typography (sp-based), and the reviewed screens avoid fixed text-container
heights; long pages scroll vertically. Interactive controls have a 48dp minimum target or a
larger target. Photos and previews have localized descriptions; decorative marks remain hidden
from accessibility services. Visible screen titles and section titles are exposed as headings.

| Screen / area | Checked | Changes |
| --- | --- | --- |
| Home | Heading, action targets, crop controls, safety call action, text wrapping | Added heading semantics to the hero title and removed single-line truncation from navigation links. |
| Capture | Back/gallery/permission/shutter/sample targets; camera and sample descriptions | Set explicit 48dp minimums for text/button actions, exposed the title as a heading, and removed the decorative arrow from the localized back label. |
| Photo quality | Preview description, warning status, contrast, flexible content | Added a localized screen heading; retained scrollable content and 48dp button targets. |
| Analysis and result | Progress/result announcements, photo and heatmap descriptions, headings, actions | Marked decorative result glyphs hidden to assistive technology and made the no-result state scrollable. |
| Disease card and helpline | Heading structure, audio/call targets, photo-free guidance | Confirmed 48dp actions, localized labels, and typography-based text. |
| History | List/detail rows, thumbnail descriptions, export/delete actions | Confirmed 72dp clickable rows and minimum-size action buttons. |
| Feedback | Radio selection, note field, save/clear actions | Exposed the question as a heading and localized the character counter. |
| Onboarding | Consent toggle, page titles, navigation targets | Confirmed heading semantics, 48dp consent/navigation targets, and vertical scrolling. |
| About | Disclaimer/privacy/credits sections and navigation | Confirmed section headings, typography, and scroll behavior. |
| About model | Metric descriptions, place/limit sections, 16123 call action | Confirmed heading semantics, descriptions, scroll behavior, and 48dp call/back targets. |
| Settings | Language selection, clear-history dialog, navigation | Confirmed radio rows and dialog actions meet the 48dp minimum. |
| Shared states and placeholders | Loading/error/offline headings, recovery actions, text scaling | Added heading semantics to loading, error, and offline titles; recovery actions already meet minimum size. |
| Theme | Custom text/background pairings | Checked primary (7.95:1), secondary (9.36:1), body (16.20:1), muted (6.07:1), amber (4.51:1), and quality status (4.79:1 / 4.84:1) pairings. All are at least 4.5:1; no theme color changes were needed. |
| English/Bangla resources | Key parity and empty values | Localized the feedback counter and improved selected farmer-facing Bangla wording. Added a JVM test: translatable keys identical across values/values-bn, no empty values, and no `translatable="false"` keys copied into values-bn (lint `Untranslatable`). |

`values/strings*.xml` and `values-bn/strings*.xml` are checked as combined resource sets by
`A11yStringsTest`. User-facing disease and model-card content supplied by the existing localized
content repository remains data-driven; this pass does not alter business logic or model results.
