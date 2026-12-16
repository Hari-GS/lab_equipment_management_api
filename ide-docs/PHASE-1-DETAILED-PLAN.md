# LabVault — Phase 1 Detailed Plan: Spring Boot Fundamentals (Book Chapter 1)

> **Companions:** `PROJECT-REQUIREMENTS.md` §6.1 (book mapping + interview list), `PHASE-PLAN.md` (Phase 1 abstract scope), `PHASE-0-DETAILED-PLAN.md` (how you got here).
> **How to use:** Do the sub-phases **in order**. Each has *Do / Check / Learn*. Commit at the end of every sub-phase (suggested messages given) — you will deliberately break things in 1.1, 1.4, and 1.6, and git is your safety net.
> **Estimated effort:** 2–3 focused sessions. **Explicit non-goals:** no web starter, no JPA/PostgreSQL, no security, no Lombok, no profiles deep-dive (Phase 7), no scattered `@Value`. Phase 1 is about the container, not features.

**Starting state (verified):** Spring Boot **4.2.0**, Java 25, `spring-boot-starter` + DevTools + `spring-boot-starter-test` (test scope). Main class `LabEquipmentManagementApiApplication` in package `com.labvault.lab_equipment_management_api`. `application.properties` contains only `spring.application.name=lab-equipment-management-api`. Phase 0 exit (clean build, `contextLoads` green, app starts and exits cleanly) is assumed — re-verify with `.\mvnw.cmd clean test` before starting.

---

## Sub-phase 1.0 — Package decision while it's cheap (15 min)

The generated base package `com.labvault.lab_equipment_management_api` works, but every class you write in Phases 1–8 will carry it. Renaming now costs minutes; renaming after 40 classes costs an afternoon. This is also your first component-scanning lesson: **the main class's package is the root of the scan.**

**Do:**
1. Decide the new base package: **`com.labvault.api`** (recommended — short, stable, clearly the API module root). Alternative if you prefer artifact-shaped naming: `com.labvault.labvault`. Pick one, record it in `PROJECT-STATUS.md`.
2. Rename using your IDE's *Rename Package/Class* refactoring (in VS Code Java: right-click package → Refactor), **not** by dragging folders/files by hand — the refactor updates package declarations and the test class together. Also rename the main class to `LabVaultApplication`.
3. If your IDE refactor struggles, the manual fallback is: create the new folders, cut/paste both Java files, fix the `package` line in each, delete the old folder. Either way, finish with `.\mvnw.cmd clean test`.

**Check:** `.\mvnw.cmd clean test` green; `src/main/java/com/labvault/api/LabVaultApplication.java` exists; no file references `lab_equipment_management_api` anymore (search the repo).

**Learn / note in `PROJECT-STATUS.md`:** `@SpringBootApplication`'s implicit `@ComponentScan` scans the annotated class's package **and subpackages only**. Keep this sentence — Sub-phase 1.1 will prove it the hard way.

**Commit:** `refactor: shorten base package to com.labvault.api`

---

## Sub-phase 1.1 — Your first bean, found by component scanning

**Goal:** A Spring-managed service you wrote, injected into another bean via constructor, observable in the startup log — with no web server.

**New files to create (structure first; write the bodies yourself):**

```
src/main/java/com/labvault/api/
├── LabVaultApplication.java        (exists)
└── startup/
    ├── GreetingService.java        (@Service)
    └── StartupPrinter.java         (ApplicationRunner)
```

1. **`GreetingService`** — a `@Service` with one method returning a hard-coded string for now, e.g. `"LabVault API — Phase 1 startup OK"`. No state, no constructor args yet.
2. **`StartupPrinter`** — implements `ApplicationRunner` (Spring Boot interface: `run(ApplicationArguments args)` executes after the context is ready). It receives `GreetingService` via a **single constructor**, stores it in a `private final` field, and logs/prints the greeting in `run(...)`.

**Constructor-injection rules to apply (and be able to defend):**
- One constructor → **no `@Autowired` annotation needed**; Spring uses it implicitly.
- Field is `final` → dependency is mandatory and immutable after construction; the object can never exist in a half-built state.
- No field injection anywhere in this project, ever. If you catch yourself reaching for it, write down why you wanted it — units tests and cycles (1.6) are the usual hidden reasons.
- Swap the runner's output from `System.out.println` to an SLF4J `Logger` (`LoggerFactory.getLogger(...)`) — you'll need logging everywhere later; learn it now while the surface is tiny. (`spring-boot-starter` already brings Logback via `spring-boot-starter-logging`.)

**Run + Check:** `.\mvnw.cmd spring-boot:run` → startup log contains your greeting line. `contextLoads` still passes.

**Experiment 1A — prove the scan boundary (deliberate failure, then revert):**
1. Commit first: `feat: add scanning-discovered startup greeting (Phase 1.1)`.
2. Move `GreetingService` to a package **outside** `com.labvault.api` (e.g. create `src/main/java/other/GreetingService.java`, keep the class name/package consistent). Run.
3. **Read the failure properly:** find the first `Caused by:` — you should see an `UnsatisfiedDependencyException` chaining to `NoSuchBeanDefinitionException` for `GreetingService`. Write down the bean-creation chain ("Error creating bean with name 'startupPrinter'...") in your notes. This chain-reading skill is the whole of Sub-phase 1.6.
4. **Fix by reverting, not by patching:** `git restore .` / move the file back, delete the stray `other/` folder, re-run green. (If you added an untracked file, delete it manually — `git restore` only reverts tracked changes.)

**Experiment 1B — singleton scope (5 minutes, stretch):** Temporarily inject `GreetingService` into a second throwaway runner (or print `System.identityHashCode(service)` from the printer twice via two constructor params of the same type). Observe: same instance. Note the precise interview phrasing: *"Spring beans are singleton-scoped by default — one instance per `ApplicationContext` — which is not the same as a mutable static/global singleton; the instance is container-managed and the context, not `static`, owns its lifecycle."*

**Learn:** IoC = the container creates, wires, and lifecycles your objects; you describe *what* you need (constructor params), the container decides *when/whenever it already exists*. Contrast with `new GreetingService()` in `main` — list three concrete things you lose (testing substitution, lifecycle callbacks, configuration injection). You'll feel the first two by Phase 5.

**Commit:** `feat: startup greeting via component scanning + constructor injection`

---

## Sub-phase 1.2 — Explicit `@Bean` configuration vs. scanning

**Goal:** One bean that scanning *cannot* create, wired by an explicit `@Configuration` class — and a defensible rule for choosing between the two mechanisms.

**Design (create these):**

```
src/main/java/com/labvault/api/
└── config/
    ├── StartupConfig.java          (@Configuration)
    └── BannerFormatter.java        (plain class — NO stereotype annotation)
```

1. **`BannerFormatter`** — a plain Java class (no `@Component`/`@Service`) whose constructor takes a `String prefix` you cannot supply by scanning. It has one method that decorates a message, e.g. `"[LABVAULT] " + message`.
2. **`StartupConfig`** — `@Configuration` class with a `@Bean` method (name it `bannerFormatter()`) that constructs `BannerFormatter` with a chosen prefix. If `GreetingService` should feed it, accept it as a `@Bean`-method parameter — Spring resolves method parameters by type, just like constructors.
3. **Rewire `StartupPrinter`** to depend on `BannerFormatter` (constructor injection, final field) and produce output like `[LABVAULT] LabVault API — Phase 1 startup OK`. Remove the old direct-to-string path.

**Check:** App starts; output is decorated; `GreetingService` is still scan-discovered; `BannerFormatter` exists *only* because of the `@Bean` method. Verify the negative cheaply: comment out the `@Bean` method → startup must fail with `NoSuchBeanDefinitionException` for `BannerFormatter`. Uncomment, green again. (Commit before this toggle.)

**Decision rule — write this in `PROJECT-STATUS.md`, it's an interview answer:**
| Situation | Mechanism |
|---|---|
| Your own class, Spring should manage lifecycle, no special construction | Stereotype annotation + scanning (`@Service`, later `@Repository`, `@RestController`) |
| Third-party/library class you don't own (can't annotate it) | `@Bean` method in your `@Configuration` |
| Construction needs explicit values/collaborators chosen by you | `@Bean` method |
| Test double / conditional replacement | `@Bean` (later phases) |

**Learn — nuances to be ready for:** (a) The bean *name* defaults to the method name (`bannerFormatter`); you can override with `@Bean("name")` / `@Bean(name=...)`. (b) `@Configuration` classes are CGLIB-proxied by default ("full" mode), so calling `bannerFormatter()` *inside* the same config class returns the same singleton bean rather than a new instance — modern Spring still uses this, and it's the reason `@Configuration` exists separately from a plain class with `@Bean` methods ("lite" mode). You don't need to demo this in Phase 1; you need to not be surprised by it in an interview. (c) Scanning is magic-by-convention; explicit `@Bean` is explicit-by-code. Mature codebases mix both deliberately, per the table.

**Commit:** `feat: explicit @Bean wiring for BannerFormatter`

---

## Sub-phase 1.3 — Type-safe configuration with `@ConfigurationProperties`

**Goal:** Replace the hard-coded greeting/prefix values with a real LabVault setting bound at startup from `application.properties` — one immutable, type-safe object, testable and override-friendly.

**The real setting to model:** the app's display identity shown in the startup banner:

```properties
labvault.app.name=LabVault
labvault.app.version=0.1.0-phase1
```

**New file:**

```
src/main/java/com/labvault/api/config/
└── AppProperties.java              (@ConfigurationProperties(prefix = "labvault.app"))
```

**Do:**
1. Write `AppProperties` as a **Java record** with components `String name`, `String version` (constructor binding, immutable, no setters — the modern 2026 idiom for config holders; note in your interview notes *why* a record beats a mutable POJO here: config is read at startup and never mutated).
2. Register it. Pick **one** mechanism and record why: put `@EnableConfigurationProperties(AppProperties.class)` on `StartupConfig` (local, explicit — recommended for a single properties class), *or* `@ConfigurationPropertiesScan` on the main class when you have several. Either is correct; mixing both is not.
3. Rewire: `GreetingService` (or `BannerFormatter`'s `@Bean` method) now builds its message from injected `AppProperties` (`name + " API v" + version`) instead of a literal. The prefix literal moves into configuration too if convenient — but keep it simple: prefix stays in `StartupConfig`, name/version come from properties.
4. Add the two properties to `application.properties` (keep `spring.application.name` — it's Spring Boot's own setting, different concern; don't confuse the two in your notes).

**Check (three runs, this is the learning):**
- `.\mvnw.cmd spring-boot:run` → banner shows `LabVault` / `0.1.0-phase1` from the file.
- Override by environment (PowerShell): set `$env:LABVAULT_APP_NAME="LabVault (env)"`, run, observe the change — then `Remove-Item Env:LABVAULT_APP_NAME`. This is **relaxed binding**: `labvault.app.name` ↔ `LABVAULT_APP_NAME`.
- Override by CLI arg: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--labvault.app.version=9.9.9-test"` → observe CLI wins over the file.

**Learn:** Precedence order (simplified): CLI args > environment variables > `application.properties`. And the boundary rule from §4.3: *configuration* (name/version/port) is fine in files; *secrets* (DB passwords, tokens) never go in committed files — Phase 7 will use env vars/secret stores. Previewing the mechanism now (env override) is the setup for that.

**Optional sub-step 1.3b (decision gate — do it only if you want the fail-fast lesson now):** Add `spring-boot-starter-validation`, put `@Validated` on `AppProperties` and `@NotBlank` on its components, then break `labvault.app.name=` (empty) and watch startup fail fast with a binding/validation error instead of running with a blank identity. Record the dependency decision in `PROJECT-STATUS.md` ("added because…; bean validation deep-dive is Chapter 2"). If you'd rather keep Phase 1 dependency-pure, skip it — no shame, just note the deferral.

**Commit:** `feat: type-safe AppProperties via @ConfigurationProperties`

---

## Sub-phase 1.4 — Auto-configuration: see it, influence it, back it off

**Goal:** Move from "auto-configuration is magic" to "auto-configuration is a list of conditional bean registrations I can read and influence."

**Do:**
1. Run with the condition report and save it: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--debug" > startup-debug.log` (in PowerShell, `>` truncates — fine for a scratch file; don't commit it, add it to `.gitignore` or delete later).
2. In the `CONDITIONS EVALUATION REPORT`, find and annotate three entries in your notes:
   - One **positive** match that explains something you observed (e.g. logging auto-configuration).
   - One **negative** match explained by a *missing class* — expected candidates in this minimal app: anything DataSource/JPA/web-server related, because those starters aren't on the classpath. Confirm the stated reason (`@ConditionalOnClass` missing …).
   - One **negative** match explained by a *bean already present* (`@ConditionalOnMissingBean`) — the "back off when the user provides their own" rule. If none is obvious in this minimal app, note that and revisit in Phase 2 (web) / Phase 3 (JPA), where back-off examples are everywhere.
3. **Influence experiment A (property):** set `spring.main.banner-mode=off` in `application.properties`, run, confirm the Spring Boot banner disappears from the log; remove the line, confirm it returns. (In Boot 4.2 the banner is logged by the logging initializer — observe, don't theorize.)
4. **Influence experiment B (back-off / exclude):** pick one auto-configuration **from your saved report** that is currently positive and harmless to exclude. Run once with it excluded via CLI (`--spring.autoconfigure.exclude=<FQCN>`), re-capture `--debug`, and diff the two reports: the class should move to *Excluded* / leave Positive matches. Revert. Safety: only exclude classes your Phase 1 app doesn't functionally depend on; if the app breaks, that's data too — read the chain, revert, note what broke and why.

**Peek inside (2 minutes, optional but memorable):** your local Maven repo now holds `spring-boot-autoconfigure-4.2.0.jar`. List its registration file, e.g. `jar tf "$env:USERPROFILE\.m2\repository\org\springframework\boot\spring-boot-autoconfigure\4.2.0\spring-boot-autoconfigure-4.2.0.jar" | findstr imports`, and open the `AutoConfiguration.imports` resource it contains. That plain-text list *is* the auto-configuration registry Boot reads at startup — demystified permanently.

**Learn:** Auto-configuration = `@ConditionalOnClass` (is the feature on the classpath?) + `@ConditionalOnMissingBean` (did the user already define it?) + `@ConditionalOnProperty`. Back-off is a *design promise*: user beans always win over auto-configured defaults.

**Commit:** nothing from the experiments (they're CLI/property toggles, reverted); commit only if you kept a note. Put findings in `PROJECT-STATUS.md` / interview notes.

---

## Sub-phase 1.5 — Starters and the dependency tree, revisited

**Goal:** Close the loop from Phase 0: prove what a starter actually brings, what test scope means in the packaged jar, and how managed versions override transitive ones.

**Do:**
1. `.\mvnw.cmd dependency:tree "-DoutputFile=deps.txt" -DoutputType=text` (or redirect). Trace by hand, in your notes:
   - `spring-boot-starter` → its direct children (expect Spring Boot core/context pieces and the logging starter).
   - Pick `spring-context`: which direct dependency brings it? (Phase 0 question — now answerable precisely.)
   - `spring-boot-starter-test` → JUnit Jupiter, AssertJ, Mockito: present at test scope.
2. Filtered views: `.\mvnw.cmd dependency:tree "-Dincludes=org.springframework:spring-context"` and the same for `org.junit.jupiter`. Notice how `-Dincludes` prunes the tree to paths that reach your target.
3. **Jar contents proof:** `.\mvnw.cmd clean package -DskipTests`, then inspect the fat jar (`jar tf target\lab-equipment-management-api-0.0.1-SNAPSHOT.jar | findstr BOOT-INF/lib`) or unzip-view `BOOT-INF/lib`. Confirm: `spring-context` jar **present**, JUnit jars **absent** (test scope never reaches the runtime jar), DevTools **absent** from the repackaged jar (runtime+optional in the POM; verify rather than trust).
4. **Version management proof:** pick one managed transitive version (e.g. the Spring Framework version). Show it is *not* written in your `pom.xml` at all — it comes from `spring-boot-starter-parent`'s dependencyManagement. Optional stretch: `.\mvnw.cmd help:effective-pom "-Doutput=effective-pom.xml"` and grep it (huge file — grep, don't read).

**Learn:** *Starter* = curated bundle + version alignment. *Scope* decides lifecycle phase (compile/test/runtime). *Nearest-definition mediation* + *managed versions* decide the single resolved version when transitives collide. Interview version: "Why doesn't my `pom.xml` contain a Spring version, and what guarantees the versions are mutually compatible?"

**Do NOT add any new dependency in this sub-phase** (except the optional 1.3b validation starter, if you already decided). If `dependency:analyze` or curiosity tempts you — park it in notes.

**Commit:** notes only (`docs: record dependency tree findings` if you commit `deps.txt`; otherwise keep scratch files out of git).

---

## Sub-phase 1.6 — Startup failure diagnostics lab (controlled breakage)

**Goal:** Deliberately cause the three failures every Spring developer meets, read each chain first-cause-first, fix, and revert. Commit before each experiment.

**Experiment F1 — missing bean (scan or registration):**
Remove `@Service` from `GreetingService` (keep the class). Run. Capture: `UnsatisfiedDependencyException` → root `NoSuchBeanDefinitionException`. Annotate the chain in notes: which bean was being created, which dependency couldn't be satisfied, which bean creation was *in progress*. Revert (`git restore`).

**Experiment F2 — bad configuration binding:**
Set `labvault.app.name=` (empty) *and*, if you did 1.3b, observe the validation failure; without 1.3b, instead delete the `labvault.app.name` line entirely and observe the binding failure for the record's required component. Capture the binder's message (it lists unbound elements — read it literally). Revert.

**Experiment F3 — circular dependency (constructor):**
Temporarily make `StartupPrinter` also injected into `GreetingService` (mutual constructor dependency). Run. Capture `BeanCurrentlyInCreationException` (or the "circular reference" diagnosis Boot prints). Note the interview point: constructor injection *surfaces* cycles at startup; field/setter injection can hide them until first use — one concrete reason constructors are preferred. Revert completely, delete the temporary coupling. Run green.

**Log anatomy (tie it together):** With one captured log, label in your notes: JVM/classpath start → logging init → environment/config binding → bean definition collection (scanning + `@Bean` + auto-config) → bean instantiation/wiring → runner execution → (Phase 0 callbacks) clean exit. Being able to narrate *this order* is 80% of the Chapter 1 interview section.

**Check:** `git status` clean after reverts; app green; your notes contain, per failure: symptom → first `Caused by` → root cause → fix. If a revert goes wrong, `git diff` is your friend — read it before typing anything else.

**Commit:** `docs: Phase 1.6 failure-diagnostics findings` (notes/status only).

---

## Sub-phase 1.7 — Consolidation, one real test, and documentation

**Goal:** End Phase 1 with exactly the intentional beans — no experiment debris — plus evidence in a test, and your interview notes written while it's fresh.

**Do:**
1. **Final structure audit.** Expected end state (adjust if setup differs, but every file must earn its place):
   ```
   src/main/java/com/labvault/api/
   ├── LabVaultApplication.java
   └── config/
   │   ├── AppProperties.java
   │   └── StartupConfig.java          (@EnableConfigurationProperties + @Bean BannerFormatter)
   └── startup/
       ├── GreetingService.java        (@Service, builds message from AppProperties)
       └── StartupPrinter.java         (ApplicationRunner, constructor-injected)
   ```
   Delete scratch files (`startup-debug.log`, `deps.txt`, `effective-pom.xml`) or ensure they're gitignored; they are not source.
2. **One small test (preview of Chapter 5, deliberately tiny):** extend the existing `LabEquipmentManagementApiApplicationTests` with a test that autowires the `ApplicationContext` (or the specific beans) and asserts: `StartupPrinter`/`GreetingService` beans exist, and `AppProperties.name()` equals the value from `application.properties`. This proves scanning + `@Bean` + config binding *in the test harness*, not just in a manual run. Keep it to a few assertions — formal testing strategy is Chapter 5 (Phase 9 in the book mapping).
3. **Full verification:** `.\mvnw.cmd clean test` green; `.\mvnw.cmd spring-boot:run` shows the banner built from properties; `git status` clean apart from intended changes.
4. **Documentation:** create/update `PROJECT-STATUS.md` (create it under the repo root if Phase 0 didn't leave one): current sub-phase complete, decisions made (package rename, registration mechanism for `AppProperties`, validation starter in/out, Boot 4.2.0 confirmation), tests run + results, experiment findings (1.1A/1.4/1.6 one-liners each), known issues (none expected), next task = Phase 2 detailed plan. Add a short *Interview notes — Chapter 1* section answering, **in your own words**: IoC, DI, `BeanFactory` vs `ApplicationContext` (high level), bean, component scanning, auto-configuration + back-off, starter, `@Configuration` vs `@Bean` vs stereotype, `@ConfigurationProperties` vs scattered `@Value`, Maven dependency management, and "how do you diagnose a failed context startup?" (answer with your 1.6 method).
5. **Tag the milestone:** `git tag phase-1-complete` after the final commit (optional but makes Phase 2 a clean starting line).

**Commit:** `feat: Phase 1 complete — fundamentals consolidation (tests + docs)` (+ tag).

---

## Phase 1 exit checklist (all must be true)

- [ ] Base package renamed to `com.labvault.api`; main class renamed; build green
- [ ] `@Service` bean discovered by scanning; injected via single constructor into an `ApplicationRunner`; greeting visible in log
- [ ] You personally reproduced and reverted the out-of-scan-package failure and read its cause chain
- [ ] `BannerFormatter` exists only via explicit `@Bean`; toggling it off breaks startup as predicted
- [ ] `AppProperties` record bound from `application.properties`; env-var and CLI overrides both demonstrated with correct precedence
- [ ] `--debug` report captured; one positive, one class-missing negative, one missing-bean negative explained; one auto-configuration excluded and the diff observed
- [ ] Dependency tree traced (`spring-context` origin identified); fat-jar `BOOT-INF/lib` inspected (JUnit absent, runtime jars present)
- [ ] Three controlled failures (missing bean, bad binding, circular) diagnosed first-cause-first and reverted; `git status` clean
- [ ] Extended `contextLoads` test asserts beans + bound properties; `clean test` green
- [ ] `PROJECT-STATUS.md` updated with decisions; Chapter 1 interview notes written in your own words
- [ ] You can explain aloud, without notes: IoC/DI, `ApplicationContext`, bean registration (scan vs `@Bean`), auto-configuration & back-off, starters, `@Configuration`/`@Bean`, `@ConfigurationProperties` vs `@Value`, Maven dependency management, and the startup-failure reading method (`PROJECT-REQUIREMENTS.md` §6.1 list)

**Bring back when done:** (1) final package tree, (2) `clean test` result line incl. test count, (3) your one-sentence explanation of why the app still exits immediately (Phase 0 insight — confirm it survived Phase 1), (4) the three failure root-causes from 1.6 in one line each, (5) any deviation + reason, (6) any error text verbatim you got stuck on. Next: detailed plan for **Phase 2 — REST API foundation (Chapter 2)**, where `spring-boot-starter-web` gets added *on purpose* and the app finally stays running.

---

## Troubleshooting (Phase 1 failures, in order of likelihood)

| Symptom | Likely cause | Fix / investigate |
|---|---|---|
| `NoSuchBeanDefinitionException` for your own `@Service` | Class outside the scanned base package (the 1.1A lesson) or stereotype annotation missing/import typo (`org.springframework.stereotype.Service` vs something else) | Check package vs main class package first; then the import; then whether the file is actually under `src/main/java` |
| New bean "randomly" not found after folder moves | File moved on disk without IDE refactor → stale package line, or the folder isn't a source root | Reopen project/import Maven changes; verify `package` declaration matches the folder |
| `AppProperties` values null / binding error saying elements not bound | Properties class not registered (no `@EnableConfigurationProperties`/`@ConfigurationPropertiesScan`), or prefix mismatch with the YAML/properties keys | Registration first, then prefix spelling (`labvault.app` ↔ `labvault.app.name`) |
| Duplicate bean errors after adding `@Bean` | Same bean created by scanning *and* `@Bean`, or two `@Bean` methods returning the same type without names | `--debug` report: search `Found bean` / overriding messages; give explicit bean names or remove one registration |
| `BeanCurrentlyInCreationException` | Real cycle (see F3) or a `@Bean` method calling another `@Bean` method in a lite-mode-looking way | Read the cycle path in the message literally; break the cycle by design (introduce the missing intermediary), don't reach for setters |
| `--debug` flag appears ignored | Quoting/argument passing through Maven on PowerShell (the `"-Dspring-boot.run.arguments=..."` quoting in this plan is deliberate) | Alternative: temporarily put `debug=true` in `application.properties`, run, remove |
| Env override didn't take effect | Variable name not relaxed-binding-equivalent, or set in a different PowerShell session than the `mvnw` run | Same terminal session; verify with `echo $env:LABVAULT_APP_NAME` before running |
| Tests pass but manual run fails (or vice versa) | Different config per environment (test resources, active profile) or stale `target/` | `clean` first; compare effective properties; check for `src/test/resources` surprises |
| VS Code red squiggles but Maven green | Java language server index lag after package refactor | `Java: Clean Java Language Workspace` or reload window; trust `mvnw` output over squiggles during refactors |
