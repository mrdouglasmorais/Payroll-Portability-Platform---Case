# AI-028 — Mobile em todas as telas/estados do wizard

**Date:** 2026-11-28  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** product-design, frontend-architecture, react-engineering, design-system  

## Prompt (redacted)

Adequar todas as telas e estados ao mobile (URL `step=agenda` + fluxo completo).

## Changes / files

- `apps/web/src/shared/styles/global.css` — overflow-x clip, padding mobile, actions full-width, mono wrap
- `apps/web/src/features/portability/portability.css` — agenda table→cards ≤720px; review/summary/status/history stack
- `apps/web/src/features/portability/components/AgendaStep.tsx` — `data-label` nas células

## Validation

- `pnpm exec vitest run …PortabilityWizard.test.tsx App.test.tsx` — 4 passed
- Browser 390×844: `docSW===vw`, agenda rows `display:grid`, actions `flex-direction:column`

## Remaining risks

- Stepper com 5 labels curtas ainda denso em &lt;360px; caption “Etapa N de 5” mitiga.
