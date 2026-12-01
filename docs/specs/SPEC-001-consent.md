# SPEC-001-consent

Status: Accepted

Source mapping: RF1. Identifiers assigned locally, not in original challenge.

## Behavior
Register opt-in for beneficiary and agreement; store unique authorization ID only after Central acceptance. Reject unauthorized access. Domain supports `REVOKED` after accepted opt-in.

## Acceptance
Given no consent, agenda access fails; after accepted opt-in, matching agreement is accessible.

## Limitations
Canal e evidência do opt-in (e da revogação) **não** são persistidos nesta versão — apenas status + `authorizationId` após aceite da Central. A revogação local (`POST /api/v1/autorizacoes/revogar`) marca `REVOKED` na plataforma; o simulador da Central **não** tem API de revoke — a autorização remota pode permanecer até limpeza de lab. Revoke **não** cancela jobs já enfileirados e, sob isolamento read-committed, **não** impede que uma criação concorrente ainda seja admitida (e enfileirada) se o check de consentimento passou antes do commit do revoke; criações posteriores ao revoke exigem consentimento ativo.

## Evidence
`PortabilityApiWebIT`, dual-stack, Playwright; unit `ConsentTest` / `RevokeConsentServiceTest` (incl. revoke HTTP 204).
