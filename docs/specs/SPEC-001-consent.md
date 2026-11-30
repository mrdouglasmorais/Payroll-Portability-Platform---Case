# SPEC-001-consent

Status: Accepted

Source mapping: RF1. Identifiers assigned locally, not in original challenge.

## Behavior
Register opt-in for beneficiary and agreement; store unique authorization ID only after Central acceptance. Reject unauthorized access. Domain supports `REVOKED` after accepted opt-in.

## Acceptance
Given no consent, agenda access fails; after accepted opt-in, matching agreement is accessible.

## Limitations
Canal e evidência do opt-in (e da revogação) **não** são persistidos nesta versão — apenas status + `authorizationId` após aceite da Central. Fluxo HTTP de revogação e trilha de evidência ficam como evolução; `Consent.revoke` existe no domínio para não fechar a porta.

## Evidence
`PortabilityApiWebIT`, dual-stack, Playwright; unit `ConsentTest` (incl. revoke).
