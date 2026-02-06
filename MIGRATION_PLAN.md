CardDemo COBOL → Java Migration Plan

Scope overview
- Source: aws-mainframe-modernization-carddemo (COBOL + CICS + VSAM + JCL + optional DB2/IMS/MQ)
- Target: Java implementation that is feature-for-feature equivalent. Validation via data parity tests against COBOL baselines where feasible and via invariant checks.

Architecture (target)
- Java language level: 21
- Packaging: Maven (multi-module optional; starting with single module for batch jobs)
- Data access:
  - VSAM/PS files → Java fixed-length records + embedded stores
    - Parsing of ASCII/EBCDIC fixed files via copybook-derived layouts (initially manual fixed offsets; option to move to JRecord/LegStar)
    - Indexed semantics (VSAM/KSDS) emulated via MapDB BTree/HTree (pure Java)
  - DB2 (optional modules) → JPA/Hibernate + PostgreSQL/H2 (to be scoped)
  - MQ (optional modules) → JMS (ActiveMQ Artemis) or in-memory dispatcher for tests
  - IMS DB (optional modules) → Hash-indexed store or embedded DB; copybook layouts retained
- Online/CICS → Spring Boot REST + Web UI (to be designed; BMS flows carried over in routes and DTOs)
- Batch/JCL → Java CLI runners per job; orchestrator scripts and docker-compose to chain
- Containerization: Multi-stage Docker (Maven build → Temurin JRE runtime)

Validation strategy
- Golden datasets: use provided app/data/ASCII and app/data/EBCDIC as inputs; generate COBOL baselines where feasible
- For batch modules:
  - Create Java runner that mirrors COBOL I-O (DDNAME ↔ file path conventions)
  - Compare Java outputs to baselines (records equality) if COBOL reference is available; otherwise validate invariants:
    - Accounting identity: new balances = old balances + Σ(transactions)
    - Category balances updated consistently with posted transactions
    - Rejected-transaction reasons match COBOL logic
  - Report metrics: processed/rejected counts match
- For online modules:
  - Unit tests on service layer reproducing CICS program logic using same copybook DTOs
  - API contract tests mimic BMS maps (request/response fields)

Milestones
1) Foundation and first batch job (DONE - scaffolding)
   - Create Java project, utilities for zoned-decimals and fixed layouts
   - Implement CBTRN02C (POSTTRAN) Java equivalent reading ASCII sources
   - Provide Dockerfile and instructions
   - Output files: tranfile.txt, updated acctdata.txt, tcatbal.txt, dalyrejs.txt
2) Expand batch coverage
   - CBTRN03C (transaction report), CBACT04C (interest calc), CBSTM03A/B (statements)
   - Add unit tests and golden baselines if obtainable; otherwise invariants
   - Add small VSAM emulator layer (cursoring) if needed by READ NEXT
3) Online (CICS) base
   - Model mapsets as REST DTOs; implement: signon, main menu, account view/update, card view/update, transaction list/view/add, billing, reports
   - Persist files in embedded store; add relational mapping option (JPA + H2) for experimentation
4) Optional modules
   - DB2 transaction type mgmt (CTTU/CTLI): map to RDBMS; translate embedded SQL to JPA/SQL
   - IMS/MQ authorizations: emulate MQ trigger and IMS record access using embedded DB; add integration tests
5) Tooling
   - Optional adoption of cb2xml/JRecord or LegStar to generate bindings from copybooks
   - Static analysis via ProLeap for program structure cross-checks

Open questions (need owner input)
- Which optional modules must be included (DB2, IMS, MQ)? Priority order?
- For validation “against the base”: Do you have baseline outputs from a recent COBOL batch run we can ingest as goldens?
- Is strict file-format parity required for outputs (record-by-record) or logical parity is acceptable where outputs are not externally consumed?
- Target runtime for online piece: Spring Boot REST-only vs full web UI?

Run book (current)
- Build image:
  - docker build -t carddemo-java .
- Jobs (via entrypoint script /app/run.sh; defaults shown):
  - Posting (CBTRN02C):
    - docker run --rm -e JOB=POST -v "":/workspace carddemo-java
    - Inputs: app/data/ASCII/{dailytran.txt,cardxref.txt,custdata.txt,trantype.txt,trancatg.txt,tcatbal.txt}
    - Outputs: java/out/{tranfile.txt,acctdata.txt,tcatbal.txt,dalyrejs.txt,validation_report.txt}
    - Validation: PostingValidator writes validation_report.txt; exit code 8 on failure; 4 if rejects>0
    - Optional regression: set CREATE_BASELINE=true to snapshot java/out/baseline; set COMPARE_WITH_BASELINE=true to diff current vs baseline (baseline_compare_report.txt)
  - Report (CBTRN03C):
    - docker run --rm -e JOB=REPORT -v "":/workspace carddemo-java
    - Inputs: java/out/tranfile.txt and app/data/ASCII refs
    - Output: java/out/transaction_report.txt
  - Interest (CBACT04C):
    - docker run --rm -e JOB=INTEREST -v "":/workspace carddemo-java
    - Inputs: java/out/{tcatbal.txt,acctdata.txt}, app/data/ASCII/{cardxref.txt,discgrp.txt}
    - Outputs: java/out/{tranfile_interest.txt,acctdata.txt (updated),acctdata_before_interest.txt,interest_validation_report.txt}
    - Validation: InterestValidator compares before/after balances and cycle resets; exit code 8 on failure
  - Statements (CBSTM03A subset):
    - docker run --rm -e JOB=STATEMENTS -v "":/workspace carddemo-java
    - Inputs: java/out/{tranfile.txt,acctdata.txt}, app/data/ASCII/{custdata.txt,cardxref.txt}
    - Outputs: java/out/{statements.txt,statements.html}
    - Note: HTML/text formatting is a faithful but simplified reproduction; totals and amounts match inputs
  - Export (CBEXPORT):
    - docker run --rm -e JOB=EXPORT -v "":/workspace carddemo-java
    - Inputs: java/out (acctdata/tranfile) and app/data/ASCII (cust/card/xref refs)
    - Output: java/out/export.bin (500-byte records for C/A/X/T/D)
  - Import (CBIMPORT):
    - docker run --rm -e JOB=IMPORT -v "":/workspace carddemo-java
    - Inputs: java/out/export.bin
    - Outputs: java/out/*_import.txt split files
  - Validate Export/Import:
    - docker run --rm -e JOB=VALIDATE_EXPORT -v "":/workspace carddemo-java
    - Compares imported files to originals (ASCII refs and java/out live files)
  - End-to-end:
    - docker run --rm -e JOB=ALL -v "":/workspace carddemo-java
    - Runs POST → REPORT → INTEREST → STATEMENTS → EXPORT → IMPORT → VALIDATE_EXPORT sequentially

Notes
- Zoned decimal handling uses EBCDIC-style overpunch in ASCII files ({/}/A-I/J-R). Utility included (ZonedDecimal).
- We kept the core logic (validation + updates) 1:1 with CBTRN02C and added Interest/job invariants; statements are present for parity (simplified formatting).
- Zoned decimal handling uses EBCDIC-style overpunch in ASCII files ({/}/A-I/J-R). Utility included (ZonedDecimal).
- We kept the core logic (validation + updates) 1:1 with CBTRN02C.
