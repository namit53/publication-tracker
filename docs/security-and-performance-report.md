# Security Integration and Performance Evaluation Report

**Repository:** `publication-tracker` (branch `fix/about-docs-snyk`)  
**Stack:** Java 25 (verified locally with JDK 23 via `-Dmaven.compiler.release=23`), Spring Boot 4.2.0, Maven, H2 / PostgreSQL, Docker, GitHub Actions

---

## (a) Static Code Analysis (SAST)

### Tool Selection
- **Evaluated:** `snyk code test --severity-threshold=high` returned `403 Forbidden (SNYK-CODE-0005)` because Snyk Code is not enabled on the `wickedluci` Snyk organization.
- **Implemented:** **SpotBugs (`4.10.5.0`) + FindSecBugs (`1.14.0`)** in [pom.xml](../pom.xml), configured with `<effort>Max</effort>`, `<threshold>Medium</threshold>`, `<failOnError>true</failOnError>`, and wired into the `test` job of [ci.yml](../.github/workflows/ci.yml) (`./mvnw -B spotbugs:check`).

### Findings & Remediation
1. **Java 25 bytecode compatibility:** Initial runs with `spotbugs-maven-plugin` `4.9.3.0` (ASM 9.7.1) failed on Java 25 class files (`Unsupported class file major version 69`). Upgrading to `4.10.5.0` (ASM 9.11) resolved all class-scanning errors (`Error size is 0`).
2. **`OpenAlexResponse` mutable list exposure (`EI_EXPOSE_REP`, `EI_EXPOSE_REP2`):** Added a defensive unmodifiable copy in the compact constructor and `results()` accessor in [OpenAlexResponse.java](../src/main/java/com/university/tracker/OpenAlexResponse.java).
3. **`PublicationController` Spring bean injection (`EI_EXPOSE_REP2`):** Excluded constructor injection of the shared `@Service` bean (`PublicationService`) in [spotbugs-exclude.xml](../spotbugs-exclude.xml).
4. **Security detectors (FindSecBugs):** `0` security findings reported across `src/main/java`.

**Final SAST Result (`.\mvnw.cmd clean test spotbugs:check "-Dmaven.compiler.release=23"`):** `0` bugs, `0` errors (`BUILD SUCCESS`).

---

## (b) Dependency Vulnerability Scanning (SCA)

### Tool Integration
- Integrated `snyk test --severity-threshold=high` into the `test` job of [ci.yml](../.github/workflows/ci.yml), running on `pull_request` and `push` to `main` whenever `SNYK_TOKEN` is present (with optional `vars.SNYK_ORG`), and enforcing failure on open `high`/`critical` vulnerabilities.

### Findings & Remediation (`98` Maven dependencies scanned)
| Stage | Total Issues | Critical | High | Open (Unignored) | Notes |
| --- | ---: | ---: | ---: | ---: | --- |
| Baseline (`postgresql@42.7.14`) | 8 | 4 | 4 | 8 | 7 in `postgresql@42.7.14`, 1 in `jaxb-core@4.0.9` |
| After `postgresql@42.7.15` upgrade | 1 | 0 | 1 | 1 | All 7 PostgreSQL CVEs resolved |
| After `.snyk` policy triage | 1 | 0 | 1 | **0** | `snyk test` exits `0` |

### Triage of Remaining Issue (`CVE-2026-92877` / `SNYK-JAVA-ORGGLASSFISHJAXB-20883142`)
- **Package:** `org.glassfish.jaxb:jaxb-core@4.0.9` (transitive via `spring-boot-starter-data-jpa@4.2.0` → `hibernate-core@7.4.15.Final`).
- **Status:** Fix pushed upstream (`master`), not yet published to Maven Central.
- **Reachability:** Not exploitable in this application—no endpoints accept or unmarshal untrusted XML (inputs are HTML form fields, OpenAlex JSON via `RestClient`, and bundled classpath `.csv`/`.txt` resources).
- **Control:** Documented in [.snyk](../.snyk) with expiry `2027-01-31` so Snyk re-prompts once an upstream release is available.

---

## (c) Container Scanning & Performance Evaluation

### Container Vulnerability Scanning
- Consolidated the separate `snyk.yml` workflow into [ci.yml](../.github/workflows/ci.yml) (`docker` job, `needs: test`) so `docker build -t publication-tracker .` executes **once** per pipeline run before `snyk container test publication-tracker --file=Dockerfile --severity-threshold=high`.
- `continue-on-error: true` remains on `Scan Docker image` until `eclipse-temurin:25-jre` base-image findings are reviewed in GitHub Actions (Docker Desktop daemon was not running locally during this verification).

### Performance Improvements & Benchmarks
1. **Pipeline efficiency:** Eliminating the duplicate `docker build` across workflows and retaining `cache: maven` in `actions/setup-java@v4` plus `dependency:go-offline` layer caching in [Dockerfile](../Dockerfile).
2. **Database query optimization:** Replaced `repo.findAll()` in [PublicationService.statistics()](../src/main/java/com/university/tracker/PublicationService.java) with targeted queries in [PublicationRepository.java](../src/main/java/com/university/tracker/PublicationRepository.java) (`count()`, `sumCitations()`, `countDistinctJournals()`, and `findAllNonBlankAuthors()`) to avoid hydrating full `Publication` entities on every dashboard load.
3. **Measured local benchmarks (JDK 23, H2 in-memory database):**
   - **Clean Maven build + 26 JUnit tests + SpotBugs:** `47.301 s` (`26` passed, `0` failed, `0` skipped; `0` SpotBugs issues).
   - **Packaged JAR (`tracker-0.0.1-SNAPSHOT.jar`) startup:** `13,689 ms` to ready.
   - **HTTP endpoint latency (5 warmed requests each):**
     - `GET /publications`: `HTTP 200` — `avg = 83.95 ms`, `max = 139.74 ms`
     - `GET /publications/1`: `HTTP 200` — `avg = 34.59 ms`, `max = 37.18 ms`
     - `GET /about.html`: `HTTP 200` — `avg = 34.33 ms`, `max = 50.52 ms`

---

## (d) Result Analysis Summary

- **Security posture:** Automated SAST (`SpotBugs + FindSecBugs`) and SCA (`Snyk` dependency scanning) now both run as failing gates in CI with `0` open findings. All 7 actionable Critical/High dependency CVEs were patched via `postgresql@42.7.15`, the 1 unpatchable transitive CVE was verified unreachable and documented with an expiry date, and `/about.html` was safely exposed without opening admin endpoints.
- **Performance posture:** CI builds one Docker image instead of two, dashboard statistics no longer materialize full entity rows, and all public endpoints respond in under `140 ms` max (`~34–84 ms` average) locally.
- **Remaining follow-up:** Review the `Scan Docker image` job output in GitHub Actions once pushed; when a patched `jaxb-core` release becomes available or before `2027-01-31`, update or remove the `.snyk` ignore entry.
