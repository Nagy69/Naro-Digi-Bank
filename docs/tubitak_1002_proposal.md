# TÜBİTAK 1002 short-term support proposal (draft)

**Title:** Zero-Trust Mobile Security Architecture for Banking-to-Infrastructure Bridges in Smart Cities
**Applicant:** [TO FILL]   **Duration:** 12 months (proposal draft)   **Field:** Mobile security / cyber-physical systems

## Problem
Smart-city services let residents pay from a phone and have that payment trigger physical actions (EV chargers, gates, meters). The same phone is on untrusted networks. Attacks such as replay, man-in-the-middle, token theft and confused-deputy abuse can turn a payment app into a path to physical actuators, and emergency access must stay available when public APIs are congested.

## Proposed solution (what the prototype already does)
- Isolated payment adapter, command interface and UI (Clean Architecture + MVVM).
- Per-command HMAC-SHA256 signatures with Android Keystore keys, nonces and timestamps; server-side re-verification and RBAC.
- Biometric + GPS-verified emergency override on a priority lane; offline queue for resident commands.
- Hash-chained local audit log.
Prototype evidence: replay/tamper/forgery suite rejected in 7 of 7 cases; host-side benchmark shows the HIGH lane at p95 52 ms vs. 228 ms for NORMAL under flood (see report).

## Work packages
1. Threat model and requirements for municipal mobile services (months 1-2).
2. Asymmetric device attestation (Keystore ECDSA) replacing the shared secret; Play Integrity checks (months 3-6).
3. Hybrid-cloud deployment, TLS + certificate pinning, DDoS/rate-limit experiments with Kali tooling (months 5-9).
4. On-device latency and availability study across real networks; geofence false-reject measurement (months 7-10).
5. Publication and open-source release (months 10-12).

## Expected outcomes
Open reference architecture, measured latency/availability data on real devices, and one conference or journal paper.

## Risks
Shared-secret limitation of the prototype; GPS spoofing; limited access to real municipal systems (mitigated by a simulated CityController).

*Submission screenshot:* [TO FILL once submitted or drafted in the funding portal]
