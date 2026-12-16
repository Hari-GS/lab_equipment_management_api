# LabVault — Phase 0 Detailed Plan (Do It Yourself)

> **Companion documents:** `PROJECT-REQUIREMENTS.md` (source of truth) and `PHASE-PLAN.md` (abstract phase overview).
> **How to use this file:** Work through the steps in order yourself. Every step has a *Do*, a *Check*, and a *Learn* box. Don't move on until the Check passes. Pasting error messages verbatim into your notes (and to me, if stuck) is far more useful than describing them.
> **Rule for this phase:** No feature code. No controllers, entities, security, or database yet. The only wins in Phase 0 are: correct toolchain, correct skeleton, app starts, app exits cleanly, git initialized.

---

## Step 0 — Verify your toolchain (already measured on this machine)

I checked this machine before writing this plan. Your results:

| Tool | Measured | Verdict |
|---|---|---|
| Java | Eclipse Temurin **25.0.5.1 LTS** (HotSpot) | ✅ Matches the Java 25 baseline |
| `JAVA_HOME` | `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot\` | ✅ Points at JDK 25 |
| Maven | **3.9.9** at `C:\Program Files\Apache\Maven` | ✅ Recent enough (you'll mostly use the wrapper anyway) |
| Git | **2.43.0** | ✅ Fine |

**Compatibility verdict for the baseline:** Spring Boot 4.x's parent POM declares `<java.version>17</java.version>` — 17 is the *minimum compile target*, not a maximum. Spring Framework 7 runs on JDK 25, so Java 25 + Spring Boot 4 is a supported combination. You will override `java.version` to `25` in your own `pom.xml` (Step 4 explains why and what that changes).

**Do:**
```powershell
java -version
mvn -version
git --version
```
**Check:** Java shows `25.0.5`, Maven shows `3.9.9` running on Java 25. You will also see a Maven warning about a *restricted method* (`org.fusesource.jansi`) — this is a harmless JDK 25 warning about Maven's own console coloring library, **not** an error in your project. Interview note: be able to say why a warning in the build tool is different from a failure in your application.

**Learn:** Why does "minimum 17" not mean "only 17"? (Hint: bytecode target vs. runtime version — you'll revisit this in Step 4.)

---

## Step 1 — Decide your Spring Boot version (5 minutes, deliberate choice)

**Measured fact (Dec 2026, Maven Central):** Latest stable is **4.2.0**; the 4.1 line is at **4.1.3**. Both declare Java 17 minimum.

**Recommendation:** Pick the latest stable version that https://start.spring.io offers you by default. If 4.1.x is offered, learning on the more mature 4.1 patch line (4.1.3) beats a just-released 4.2.0 — patch maturity and book alignment matter more than minor-version novelty. If the site only offers the newest stable, accept it and record the decision (Step 7). Do **not** pick any `-M`, `-RC`, or `SNAPSHOT` version.

**Learn:** This is the "closest supported combination" rule from `PROJECT-REQUIREMENTS.md` §4.1 in action: we checked, no downgrade was needed, and the version choice is documented rather than accidental.

---

## Step 2 — Generate the skeleton with Spring Initializr

**Do:** Go to https://start.spring.io and set exactly:

| Field | Value | Why |
|---|---|---|
| Project | Maven | Agreed build tool |
| Language | Java | — |
| Spring Boot | Latest stable shown (see Step 1) | — |
| Project Metadata → Group | `com.labvault` | Reverse-domain style groupId; change later if you publish under your own domain |
| Artifact | `lab-equipment-management-api` | Matches this folder/repo name |
| Name | `LabVault` | Product name (`PROJECT-REQUIREMENTS.md` §1.1) |
| Packaging | Jar | Executable jar for a monolith |
| Java | **25** | Agreed baseline (this sets `java.version` in the generated POM) |

**Dependencies (add ONLY these two):**

1. `Spring Boot DevTools` — *optional, recommended for learning:* auto-restart on save later. Trade-off to note: it's a development-only aid; never rely on it for correctness in tests/production. If it complicates your IDE setup (VS Code sometimes needs `spring-boot-devtools` + a manual build), you may skip it now and add it in Phase 1 — record which you chose.
2. `Spring Boot Starter Test` — generates the `contextLoads` test scaffold. You need it to prove the context loads (Step 5).

**Explicitly do NOT add yet:** Spring Web, Spring Data JPA, PostgreSQL Driver, Spring Security, Lombok, Actuator. Each gets added in the phase that justifies it. Adding them now teaches you nothing about what each one *does* — and hides startup failures behind more moving parts.

Click **Generate**, download the ZIP.

**Check:** The ZIP contains `pom.xml`, `mvnw`, `mvnw.cmd`, `src/`, `.gitignore`, `HELP.md`. Open `pom.xml` and confirm `<java.version>25</java.version>`.

**Learn:** A "starter" is not a library — it's a curated bundle (one direct dependency that brings a compatible set of transitive dependencies). You just used your first one (`spring-boot-starter-test`).

---

## Step 3 — Unpack into THIS folder, carefully

Your current folder already contains `PROJECT-REQUIREMENTS.md`, `PHASE-PLAN.md`, and this plan. The generated ZIP does not collide with those filenames, so:

**Do (PowerShell, from this project folder):**
```powershell
Expand-Archive -Path "$env:USERPROFILE\Downloads\labvault.zip" -DestinationPath . -Force
```
(use your actual download filename/path), or unzip manually with Explorer into this folder.

**⚠️ OneDrive warning — read before Step 7:** This project lives under OneDrive. OneDrive syncs `target/` build output constantly, can hold file locks on jars Maven is writing, and sometimes corrupts Git's index. Nothing breaks *today* (Phase 0 does almost no file churn), but before Phase 3 (database + heavy builds) strongly consider moving the project to a non-synced path like `C:\dev\lab-equipment-management-api`. Decide now, note it, don't be forced into it mid-phase later.

**Check:** Folder now looks like:
```
lab-equipment-management-api/
├── PROJECT-REQUIREMENTS.md
├── PHASE-PLAN.md
├── PHASE-0-DETAILED-PLAN.md
├── pom.xml
├── mvnw / mvnw.cmd
├── .gitignore
├── HELP.md
└── src/
    ├── main/java/com/labvault/.../LabVaultApplication.java
    ├── main/resources/application.properties
    └── test/java/.../LabVaultApplicationTests.java
```

**Learn:** Find the main class. It's ~15 lines. Read every line and annotate it: `@SpringBootApplication` (what 3 annotations does it meta-combine?), `SpringApplication.run(...)` (what is it doing besides calling your method?), and why the class sits in `com.labvault` (component scanning scans this package and below — remember this for Phase 1).

---

## Step 4 — Read `pom.xml` like an engineer (30 minutes, no skipping)

Open the generated `pom.xml` and answer these in your own words in a notes file. This is the core Chapter 1 Maven learning:

1. **Parent:** `<parent>` → `spring-boot-starter-parent`. What does inheriting it give you? (dependency *management* — versions for Spring/Hibernate/Jackson etc. are pinned centrally so you don't write versions for managed dependencies)
2. **Your override:** `<java.version>25</java.version>` in `<properties>`. The parent says 17; your property wins for `maven.compiler.release`. What decides compile target vs. runtime JDK? What breaks if someone with JDK 17 opens this project?
3. **Plugins:** What does `spring-boot-maven-plugin` do differently from `maven-compiler-plugin`? (repackage into an executable fat jar + `spring-boot:run`)
4. **The wrapper:** `mvnw.cmd` — why does the project ship its own Maven? (everyone who clones builds with the *same* Maven version; check `maven-wrapper.properties` for the pinned version)
5. Run `.\mvnw.cmd dependency:tree` and find: where does `spring-context` come from? From which direct dependency? This is your first transitive-dependency hunt.

**Check:** You can explain, without looking, how "I didn't write a version for Spring anywhere" still produces a build where every version is pinned.

**Learn:** Dependency management vs. dependency declaration — the single most misunderstood Maven/Spring Boot mechanic in interviews.

---

## Step 5 — Build and run the tests (first proof it works)

**Do:**
```powershell
.\mvnw.cmd clean test
```
(`clean` deletes `target/`; `test` compiles and runs the generated `contextLoads` test, which boots the full application context with no web server and no beans of your own.)

**Check:** `BUILD SUCCESS`, `Tests run: 1, Failures: 0`. The log line to find: `Started LabVaultApplicationTests`.

If it fails, **stop and read the first** `Caused by:` line in the stack trace — not the last. Bring me that line if stuck. Common Phase 0 failures are in the troubleshooting table at the end of this plan.

**Learn:** What does `contextLoads` actually prove? (Component scanning + auto-configuration produced a working `ApplicationContext`.) What does it *not* prove? (Nothing about HTTP, database, or your own beans — correct, they don't exist yet.)

---

## Step 6 — Run the app and understand the "it exited immediately" moment

**Do:**
```powershell
.\mvnw.cmd spring-boot:run
```
**Watch the log in this order and annotate each line:**
1. `Starting LabVaultApplication ... using Java 25`
2. `No active profile set` ← remember this line; profiles are a Phase 7 topic
3. `Started LabVaultApplication in X seconds`

**Then the process ends.** Exit code 0. This surprises everyone the first time.

**Learn (the key Phase 0 insight):** A Spring Boot app with no web server and no non-daemon background threads has *no reason to stay alive* — the context starts, there's no work queued, the JVM exits cleanly. This is correct behavior, not a bug. In Phase 2, adding `spring-boot-starter-web` starts an embedded Tomcat on port 8080, which is a non-daemon thread, and the app stays up. You now understand *why* a web starter changes process lifetime — most developers never notice this.

**Stretch (optional, teaches auto-configuration):** Run with the condition-evaluation report:
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--debug"
```
Grep the `CONDITIONS EVALUATION REPORT`: `Positive matches` (auto-configurations that fired) vs `Negative matches` (backed off). You don't need to understand every line in Phase 0 — just notice that auto-configuration is *conditional*, which is Phase 1's core concept.

**Check:** You can explain in one sentence why the app exited, and in one sentence what will change that in Phase 2.

---

## Step 7 — Configuration, git, and the status file

### 7a. Minimal real configuration
Open `src/main/resources/application.properties`. The generated file is nearly empty — add the one real setting Phase 0 needs:
```properties
spring.application.name=labvault
```
**Learn:** Why does this belong in the file and not hardcoded in Java? (Externalized configuration, Chapter 1 concept; environment-specific values and secrets come in Phase 7 — never commit passwords, per §4.3.)

Decide deliberately: you may rename to `application.yml` later; for Phase 0, `.properties` is fine and simpler. Either is supported; mixing both is not.

### 7b. Git init
```powershell
git init
git status
```
Check `.gitignore` (generated) ignores `target/`, IDE files, and — verify this yourself — would it ignore a `.env` file if one existed? (Initializr's `.gitignore` typically does *not* cover `.env`; add a line for it now as a habit, even though no `.env` exists yet.)

Then check `git status` output: every file should be a source/config/doc file. **If `target/` appears in untracked files, stop — fix `.gitignore` first.** (And recall the OneDrive warning from Step 3 before committing build output.)

Commit with a clear first message, e.g. `chore: scaffold LabVault Spring Boot project (Phase 0)`. No remote/push this phase unless you want one.

### 7c. Create `PROJECT-STATUS.md`
Per `PROJECT-REQUIREMENTS.md` §10.7, create it now with: current phase (0), toolchain versions measured in Step 0, the Spring Boot version you chose and why (Step 1 decision), DevTools in/out decision (Step 2), OneDrive decision (Step 3), tests run + result, next task (Phase 1 detailed plan).

**Check:** Repository has exactly one clean commit; `git status` is clean (after commit); nothing under `target/` is tracked (`git ls-files | findstr target` returns nothing).

---

## Step 8 — README stub

Replace/augment `HELP.md` expectations with a short `README.md` containing only: project name + one-line purpose (from `PROJECT-REQUIREMENTS.md` §1.2), prerequisites (JDK 25, Maven wrapper included), how to build (`.\mvnw.cmd clean test`), how to run (`.\mvnw.cmd spring-boot:run` — note: exits immediately until Phase 2, and why), and a link to `PROJECT-REQUIREMENTS.md` / `PHASE-PLAN.md`. Nothing more — documentation grows with the project.

---

## Step 9 — Phase 0 exit verification (all must be true)

- [ ] `.\mvnw.cmd clean test` → `BUILD SUCCESS`, `contextLoads` passes
- [ ] `.\mvnw.cmd spring-boot:run` → `Started LabVaultApplication`, clean exit, code 0
- [ ] `.\mvnw.cmd dependency:tree` runs; you found where `spring-context` comes from
- [ ] Git repo initialized, one commit, `target/` not tracked, `.env` ignored
- [ ] `PROJECT-STATUS.md` created with your decisions recorded
- [ ] `README.md` stub exists
- [ ] You can explain, out loud, without notes: application context, bean, component scanning (where the main class sits and why), auto-configuration (the `--debug` report), starter, `@ConfigurationProperties` *preview* (you'll write one in Phase 1 — for now: "type-safe external config, one class instead of scattered `@Value`"), and Maven dependency management. Use the Chapter 1 interview list in `PROJECT-REQUIREMENTS.md` §6.1 as your self-test.

**Bring back to me:** (1) the `mvnw clean test` result line, (2) the `Started LabVaultApplication in ...` line with its time, (3) your `dependency:tree` answer for `spring-context`, (4) any decision you deviated on (DevTools, Boot version, OneDrive) and why, (5) any error text verbatim if you hit one. Then we write the Phase 1 (Chapter 1) detailed plan together.

---

## Troubleshooting (Phase 0 failures, in order of likelihood)

| Symptom | Likely cause | Fix / investigate |
|---|---|---|
| `invalid target release: 25` or `release version 25 not supported` | IDE or Maven is using JDK 17 (not `JAVA_HOME`'s 25) | In VS Code: Java extension → check the *project* JDK; run `java -version` inside the VS Code terminal — if it differs from the PowerShell terminal, the extension picked another JDK. Set it explicitly. |
| Maven warning about `org.fusesource.jansi` restricted method | Known noise: Maven 3.9.9's console library on JDK 25 | Ignore. Not your bug, not a build failure. |
| `.\mvnw.cmd` not recognized | You're not in the project root, or Step 3 unzip landed in a subfolder | `cd` to the folder containing `pom.xml`; re-check the Step 3 tree. |
| `contextLoads` fails with `No qualifying bean` / context error | Something was added beyond the Step 2 dependency list, or a config property typo | Read the *first* `Caused by:`; check `git status` for files you didn't intend to create. |
| App runs but immediately errors `Unable to start web server` | You added `spring-boot-starter-web` early (against Step 2) **and** port 8080 is taken — or you expected a server Phase 0 doesn't have | Remove the web starter until Phase 2; Phase 0's clean exit is correct behavior (Step 6). |
| `git status` shows thousands of `target/` files | `.gitignore` missing/not applied, possibly mangled by OneDrive sync | Stop, fix `.gitignore` (`target/` line), `git rm -r --cached target` if anything was staged. Consider the non-OneDrive move. |
| Build is very slow first run | Normal: downloading the dependency tree from Maven Central | Wait. Subsequent builds use `~/.m2/repository` cache. |

---

## Explicitly NOT in Phase 0

No controllers, DTOs, entities, repositories, PostgreSQL, security, Lombok, Actuator, Docker, or frontend. If you feel the urge, write it in `PROJECT-STATUS.md` under "parked ideas" and keep going — scope discipline *is* a Phase 0 skill, and it's exactly what `PROJECT-REQUIREMENTS.md` §10.1 asks for.
