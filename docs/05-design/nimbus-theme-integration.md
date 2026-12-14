# Nimbus admin theme integration

Kids Klub Studio uses the **Nimbus** admin chrome from the sibling **`admin-theme`** repository as a **Maven library**,
not as a copy-pasted tree in this repo.

| Maven coordinates | Value |
|---|---|
| `groupId` | `com.admintheme` |
| `artifactId` | `nimbus-theme` |
| `version` | `0.1.0-SNAPSHOT` (align with `admin-theme` / `nimbus-theme/pom.xml`) |
| Source module | `admin-theme/nimbus-theme/` in the workspace |

**Decision:** [ADR-031](../02-architecture/architecture-decisions.md#adr-031-nimbus-theme-maven-dependency-for-admin-ui).

---

## 1. What the JAR provides

Classpath resources (served automatically by Spring Boot):

- `templates/nimbus/` — layouts (`app`, `auth`, `horizontal`, `blank`, `front`), fragments, reusable components
- `static/nimbus/` — layered CSS (`tokens.css`, components), `nimbus.js`, images

Java types under `com.admintheme.nimbus`:

- `NavigationRegistry` (interface) — **the host app implements this once**
- `NimbusModelAdvice` — exposes `navSections`, `currentPath`, `activeNavItem`, `breadcrumbTrail` to every view
- `StatusTones`, `Tone` — map production/publishing statuses to badge tones

Do **not** depend on the runnable `admin-theme` demo artifact or copy `templates/demo/**`.

---

## 2. Maven dependency (Kids Klub)

In `kids-klub/pom.xml` (Phase 3 onward; pin the version in `implementation-decisions.md`):

```xml
<properties>
    <nimbus-theme.version>0.1.0-SNAPSHOT</nimbus-theme.version>
    <bootstrap.version>5.3.8</bootstrap.version>
    <bootstrap-icons.version>1.13.2</bootstrap-icons.version>
</properties>

<dependencies>
    <dependency>
        <groupId>com.admintheme</groupId>
        <artifactId>nimbus-theme</artifactId>
        <version>${nimbus-theme.version}</version>
    </dependency>
    <!-- WebJars must match nimbus-theme (see admin-theme pom / nimbus.css imports) -->
    <dependency>
        <groupId>org.webjars</groupId>
        <artifactId>bootstrap</artifactId>
        <version>${bootstrap.version}</version>
    </dependency>
    <dependency>
        <groupId>org.webjars.npm</groupId>
        <artifactId>bootstrap-icons</artifactId>
        <version>${bootstrap-icons.version}</version>
    </dependency>
    <dependency>
        <groupId>org.webjars</groupId>
        <artifactId>webjars-locator-lite</artifactId>
    </dependency>
    <!-- Animate.css + Chart.js remain Kids Klub WebJars per ADR-017 -->
</dependencies>
```

### Install the library locally

The theme is not on Maven Central. Before the first `kids-klub` build:

```powershell
cd ..\admin-theme\nimbus-theme
..\mvnw.cmd install
```

CI must run the same step (or publish `nimbus-theme` to a private registry).

---

## 3. Application wiring

1. **Component scan** — include `com.admintheme.nimbus` (for example `@SpringBootApplication(scanBasePackages = {"com.kidsklub", "com.admintheme.nimbus"})` on `KidsKlubApplication`, or an explicit `@Import(NimbusModelAdvice.class)` plus a scan of nav types only).

2. **`KidsKlubNavigation`** — one `@Component` implementing `NavigationRegistry` with Kids Klub routes (dashboard, catalog, projects, jobs, approvals, calendar, channels, analytics, library, settings). Use `sec:authorize` in fragment parameters where a link is role-specific.

3. **Page templates** — live under `templates/<module>/…` in this repo. Each page uses Layout Dialect:

   ```html
   <html layout:decorate="~{nimbus/layouts/app}"
         xmlns:layout="http://www.ultraq.net.nz/thymeleaf/layout">
   ```

   Compose body content from `nimbus/components/*` fragments (stat cards, tables, page header, forms, modals).

4. **Auth screens** — `layout:decorate="~{nimbus/layouts/auth}"` with the same generic login error rules as [ui-ux-design.md](ui-ux-design.md).

5. **Kids Klub branding** — Nimbus default tokens are teal + Inter. Kids Klub **overrides** brand tokens in a host-only file (do not edit files under `static/nimbus/` in the JAR):

   - `src/main/resources/static/css/kidsklub-theme.css` — map `--nm-primary*` and related tokens to [ui-ux-design.md §2](ui-ux-design.md) (`--kk-*` palette)
   - Load it **after** `/nimbus/css/nimbus.css` from a small layout fragment in `templates/fragments/kidsklub-head.html`

   Java2D/video fonts (**Baloo 2**, **Nunito**) stay under `fonts/` for rendering; the admin UI may use Inter from Nimbus or add Baloo/Nunito in the host CSS if product wants parity.

6. **App-specific JS** — `static/js/` modules (`job-progress.js`, `artwork-preview.js`, …) per [ui-ux-design.md §7](ui-ux-design.md). No inline scripts (CSP).

7. **Domain-only fragments** — `status-badge` for `VideoJob` / `VideoProject` statuses, `media.html` (video player, SVG preview), and CSRF-aware `confirmModal` wrappers may live in `templates/fragments/kidsklub/` and call into Nimbus components where possible.

---

## 4. Thymeleaf layout map (replaces custom `layout/main.html`)

| Concern | Nimbus layout | Kids Klub usage |
|---|---|---|
| Signed-in admin | `nimbus/layouts/app.html` | All dashboard/catalog/production screens |
| Login | `nimbus/layouts/auth.html` | `/login` (Phase 3) |
| Minimal chrome | `nimbus/layouts/blank.html` | Print/export, embed previews (if needed) |
| Public legal | `nimbus/layouts/front.html` | Privacy/terms on 16A host (OAuth) |

Sidebar structure matches [ui-ux-design.md §3](ui-ux-design.md); only labels and URLs differ from the Nimbus demo.

---

## 5. Testing

- **ArchUnit:** `shared` must not depend on `com.admintheme` except through web configuration; feature modules must not import theme classes (navigation is wired in `dashboard` or `shared.config`).
- **MockMvc:** layout smoke on `/` and `/login` returns 200 with expected Nimbus landmarks (`nm-sidebar`, etc.).
- **Visual:** optional manual check at 375 px and 1280 px in light/dark when changing `kidsklub-theme.css`.

---

## 6. References (admin-theme repo)

When `kids-klub` and `admin-theme` are **sibling folders** (same parent directory), open:

- `admin-theme/docs/component-library.md` — fragment contracts, `Nimbus.charts`, lint rules
- `admin-theme/docs/design-language.md` — tokens and archetypes
- `admin-theme/docs/reuse-guide.md` — install and wire-up checklist
- `admin-theme/nimbus-theme/README.md` — module build