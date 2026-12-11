# MediTrace

[![build](https://github.com/BhavikBahirwani/meditrace/actions/workflows/build.yml/badge.svg)](https://github.com/BhavikBahirwani/meditrace/actions/workflows/build.yml)

**Scan. Verify. Trust your medicine.**

MediTrace is a blockchain-based medicine supply-chain traceability system for India, built as a Java web application (Servlets + JSP + JDBC + MySQL). Every pack gets a unique code at the factory. Each step from **Manufacturer → Distributor → Pharmacy** is sealed into a tamper-evident chain of SHA-256 blocks. A customer scans the QR on the pack and immediately sees one of:

| Result | Meaning |
|---|---|
| 🟢 **Genuine** | The code exists and every record matches what was sealed on the blockchain. |
| 🔴 **Tampered** | A database record (batch details, pack list, handover or block) was changed after it was sealed. |
| 🟠 **Possible fake** | The code was already sold to a customer, so this pack probably carries a copied QR. |
| ⚫ **Not found** | No pack is registered with this code. |

---

## 1. Problem

Fake and substandard medicines are a serious public-health problem in India. Packs pass through many hands (manufacturer, C&F agent, distributor, retailer). Records are kept in separate, easily edited systems, and a customer at the counter has no way to check what they are buying. Counterfeiters exploit this by copying genuine packaging, including printed codes.

MediTrace answers three questions:
1. **Is this pack real?** Every pack code is registered at the factory.
2. **Has anyone changed its history?** Records are fingerprinted into a hash-linked chain, so any later edit is detectable.
3. **Is this code being reused?** A code that was already sold, and is now scanned again, is flagged as a possible copy.

## 2. Features (Review 1)

- Registration and login for the three roles, with PBKDF2 password hashing, sessions and role-based access control
- **Blockchain core in plain Java**:
  - SHA-256 blocks, proof-of-work (difficulty 2) and a genesis block
  - full verification of every hash and every link
- **Miner thread**: a `BlockingQueue` producer-consumer that seals each transaction into a block in the background
- **Chain validator**: re-verifies the whole chain from MySQL every 2 minutes (`ScheduledExecutorService`)
- **Batch registration** in a single JDBC transaction (batch + N packs + REGISTER record, commit/rollback)
- **Public verify page** (mobile-first):
  - status card in 4 states
  - product facts
  - journey timeline showing block numbers and hashes
  - recall and expiry warnings
  - every scan logged
- **Role dashboards**:
  - header in the role's area colour
  - live stats, recent activity, stock and scans, all from the DB
  - a "chain verified" banner
- **Seed data**: realistic Indian demo data, plus a scripted live tamper demo
- **Tests**: 22 JUnit 5 tests for the blockchain, the Miner thread, passwords and JSON

## 3. Features (Review 2)

**Custody handovers, end to end** (`HandoverService`, `HandoverServlet`)
- The manufacturer ships packs of a batch to a distributor. The distributor confirms receipt and ships on to a pharmacy. The pharmacy confirms receipt and marks packs **sold** at the counter, with the city of sale.
- Every rule is checked on the server: the role may ship to the next role only, you must hold the packs, the quantity must be available, and the batch must not be recalled or expired. Breaking an ownership or role rule gives HTTP 403; a validation problem gives a red message.
- Each handover is **one JDBC transaction**: lock the sender's packs (`SELECT … FOR UPDATE`), insert the HANDOVER record, move the packs to the receiver (IN_TRANSIT), and link the exact packs (`transaction_packs`). Then commit, or roll back on any error. After the commit the Miner seals it.
- The block also seals `packsHash`, a fingerprint of the exact packs in the handover. Adding or removing a pack in a sealed handover makes the pack read **Tampered**.
- Each pack shows its **own** journey: if a consignment was split, a pack only lists the handovers it actually travelled in. A consignment that has not been confirmed yet shows as "In transit".
- Dashboard forms use Post/Redirect/Get, so refreshing never repeats a handover. Green and red flash messages appear in the role's area colour.

**Printable QR labels** (`LabelServlet`, `QrCodeUtil`, ZXing)
- `/manufacturer/labels?batch=B1023` shows one QR label per pack. Each QR encodes `http://localhost:8080/meditrace/verify?code=<pack code>`, so a phone camera opens the verify page directly.
- The QR codes are inline SVG, so they print sharply. A print stylesheet puts 3 labels per row on A4 and hides everything else.
- The base URL is the `meditrace.publicBaseUrl` context parameter in `web.xml`. Set it to your laptop's LAN address to scan with a real phone during the demo.

**Report fake** (`ReportService`, `ReportServlet`)
- *Tampered*, *Possible fake* and *Not found* results show a **"Report this pack"** form. Each report is tied to the scan that showed the warning, so a genuine pack cannot be reported and each scan is reported once.
- The form uses Post/Redirect/Get and shows a thank-you page with a reference number. Invalid input comes back with the customer's text kept. A hidden honeypot field drops spam bots.
- The manufacturer whose batch the code claims (`MT-<batch>-…`) sees open reports on the dashboard, including reports about forged codes that match no pack. They can move each report from *Open* to *Investigating* to *Closed*.

**RSA digital signatures** (`SignatureUtil`, `RecordSigner`)
- Every participant gets an **RSA-2048 key pair** at registration (older accounts get one at their next login).
- The public key is stored in `users.public_key`. The private key is stored only **encrypted with AES-256-GCM** under a key derived from the user's own password (PBKDF2). It is unlocked into memory at login, never written to the session store.
- When a batch is registered or shipped, the acting user signs the record (SHA256withRSA over `txHash` plus the batch or pack-list fingerprint), inside the same JDBC transaction.
- The block seals the signature and a fingerprint of the signer's public key. The verify page checks both and shows **"Signed by XYZ Pharma Pvt. Ltd. ✓"**.
- A swapped public key, or an insider who rewrites a record **and re-mines the whole chain**, is reported as *Tampered*: they cannot forge the signature without the private key.

**Code quality, testing and CI**
- **177 tests**: JUnit 5 and Mockito unit tests for every service; DAO integration tests on H2 in MySQL mode; servlet and filter tests; end-to-end tests with the real Miner thread (sealing, tampering, a re-mined forgery); and a test that loads `sql/seed.sql` and checks every demo code.
- **JaCoCo** line coverage: service 94%, blockchain 81%, DAO 83%, filters 100%, whole project 81%.
- **Checkstyle** (Google style, 4-space indent): 0 warnings. Every public class and method has Javadoc.
- **GitHub Actions** builds and tests every push and pull request on JDK 17, and uploads the coverage report.
- Constructor dependency injection (`ConnectionProvider`) lets the same DAOs run on MySQL or H2.

### New screens

| Verify page: every step signed | Report fake form |
|---|---|
| ![Journey with "Signed by" badges](docs/screens/verify-signed-journey.jpg) | ![Report this pack form](docs/screens/report-fake-form.jpg) |
| **Distributor dashboard: incoming, ship, key status** | **Printable QR labels** |
| ![Distributor dashboard](docs/screens/distributor-dashboard.jpg) | ![QR labels for batch B1025](docs/screens/qr-labels.jpg) |
| **Manufacturer: open customer reports** | |
| ![Open customer reports](docs/screens/manufacturer-reports.jpg) | |

## 4. Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 bytecode (built with JDK 24) |
| Web | Jakarta Servlet 6.0, JSP 3.1, JSTL 3.0 (no frameworks) |
| Server | Apache Tomcat 10.1 |
| Database | MySQL 8 via JDBC (`mysql-connector-j`), no ORM |
| Build | Maven, through the Maven Wrapper (`mvnw` / `mvnw.cmd`); no Maven install needed |
| UI | Plain HTML + one CSS file. Fonts: Bricolage Grotesque, Atkinson Hyperlegible Next / Mono |
| QR codes | ZXing core (inline SVG) |
| Security | PBKDF2 passwords; RSA-2048 signatures and AES-256-GCM key storage (JDK crypto only) |
| Tests | JUnit 5, Mockito, H2 (MySQL mode), JaCoCo coverage, Checkstyle |
| CI | GitHub Actions (`.github/workflows/build.yml`), JDK 17 |

## 5. Architecture

```
Browser ──HTTP──► EncodingFilter ─► AuthFilter (role check) ─► Servlets ─► Services ─► DAOs ─► MySQL
                                                                   │            │
                                                                   ▼            ▼
                                                                 JSPs     Blockchain (in memory)
                                                                            ▲         ▲
                                                Miner thread (BlockingQueue)┘         └ ChainValidator (every 2 min)
```

The layers each have one job:
- **Servlets**: read the request, call one service and forward to a JSP.
- **Services**: hold the business rules (verification, batch registration, handovers, reports, ledger).
- **DAOs**: run SQL with `PreparedStatement` only.

The `blockchain` package is pure Java with no JDBC, so it is unit-testable. It reaches the database only through the `LedgerGateway` interface.

Detailed diagrams are in [docs/architecture.md](docs/architecture.md), [docs/class-diagram.md](docs/class-diagram.md) and [docs/er-diagram.md](docs/er-diagram.md).

### How tamper detection works
1. When a batch is registered, the Miner seals a **REGISTER** block. It holds `txHash` (the fingerprint of the transaction row) and `batchHash` (the fingerprint of the batch details **and every pack code**).
2. Every handover becomes a **HANDOVER** block with its own `txHash`. Each block stores the previous block's hash, so the blocks form a chain.
3. When a customer scans, `VerificationService` re-reads the rows from MySQL, recomputes the fingerprints and compares them with the sealed values. It also checks that the stored block still hashes correctly and matches the trusted in-memory chain.
4. A HANDOVER block also seals `packsHash`, the fingerprint of exactly which packs travelled.
5. Signed records carry the acting user's RSA `signature` and the fingerprint of their public key (`signerKey`). The signature is checked against the user's public key, so even a re-mined chain cannot fake who performed a step.
6. If anything differs, the result is **Tampered**, and the page says which record changed.

`blocks.data_json` is stored as `TEXT`, not MySQL's `JSON` type. A `JSON` column re-formats the text, which would change the hash.

## 6. Folder structure

```
meditrace/
├── pom.xml                     Maven build (WAR), JaCoCo, Checkstyle
├── mvnw, mvnw.cmd, .mvn/       Maven Wrapper
├── CHANGELOG.md                what changed in each review
├── .github/workflows/build.yml CI: build + test on every push / PR
├── config/checkstyle/          Checkstyle rules (Google style, 4-space indent)
├── sql/
│   ├── schema.sql              9 tables, keys and constraints
│   ├── seed.sql                Indian demo data with real, signed handovers (password: demo1234)
│   └── demo_tamper.sql         live tamper demo for the review
├── docs/                       ER, class and architecture diagrams (Mermaid); screens/ screenshots
└── src/
    ├── main/java/com/meditrace/
    │   ├── model/              User (abstract) → Manufacturer/Distributor/Pharmacy, Role, Batch, Pack, …
    │   ├── blockchain/         Block, Blockchain, Miner, ChainValidator, Hashable, Verifiable, …
    │   ├── dao/                GenericDAO<T,ID>, AbstractDAO, RowMapper, 8 DAOs (constructor-injected connections)
    │   ├── service/            Auth, Batch, Handover, Report, Verification, Ledger, Dashboard services; RecordSigner
    │   ├── servlet/            Home, Login, Register, Logout, Verify, Dashboard, Batch, Handover, Label, Report
    │   ├── filter/             EncodingFilter, AuthFilter
    │   ├── listener/           AppContextListener (starts / stops Miner and validator)
    │   ├── exception/          MediTraceException hierarchy
    │   └── util/               DBConnection, ConnectionProvider, PasswordUtil, HashUtil, SignatureUtil, QrCodeUtil, …
    ├── main/resources/
    │   └── db.properties.example   copy to db.properties (git-ignored)
    ├── main/webapp/
    │   ├── css/style.css       the only stylesheet
    │   ├── WEB-INF/web.xml     filters, JSP config, error pages
    │   └── WEB-INF/jsp/        pages + fragments (not directly reachable by URL)
    ├── test/java/              JUnit 5 + Mockito tests; testsupport/ (H2, mocks, seed loader); tools/SeedSigner
    └── test/resources/h2/      H2 copy of the schema for integration tests
```

## 7. Database (ER description)

| Table | Purpose | Key relationships |
|---|---|---|
| `users` | Every participant; `role` ENUM (MANUFACTURER / DISTRIBUTOR / PHARMACY), PBKDF2 `password_hash`, company, city, licence, RSA `public_key`, encrypted `private_key_enc` | — |
| `batches` | One production batch (batch no., medicine, strength, dates, MRP, pack count) | `manufacturer_id → users` |
| `packs` | One row per physical pack; `pack_code` (e.g. `MT-B1023-7F3A9C`), `status` IN_CHAIN / IN_TRANSIT / SOLD, `sold_city` | `batch_id → batches`, `current_holder_id → users` |
| `blocks` | The persisted blockchain: `block_index`, `prev_hash`, `hash`, `nonce`, `timestamp`, `data_json`, `signature` | linked to each other by `prev_hash` |
| `transactions` | REGISTER / HANDOVER events, each sealed into one block; `received_at` (receiver confirmed), RSA `signature` of the acting user | `batch_id → batches`, `from_user_id`/`to_user_id → users`, `block_index → blocks` |
| `transaction_packs` | Exactly which packs travelled in each handover (pack-level journeys, sealed as `packsHash`) | `tx_id → transactions`, `pack_id → packs` |
| `scans` | Every customer verification and its result (unknown codes too) | `pack_id → packs` (nullable) |
| `reports` | Customer complaints about suspected fakes | `scan_id → scans` (nullable) |
| `recalls` | Batches withdrawn from the market | `batch_id → batches`, `issued_by → users` |

Cardinalities:
- A manufacturer has many batches, a batch has many packs, and a batch has many transactions.
- Each transaction is sealed into exactly one block.
- A handover carries many packs, and a pack travels in many handovers (`transaction_packs`).
- A pack has many scans.

`CHECK` constraints enforce positive MRP and pack counts, and expiry after manufacture.

## 8. Setup (Windows)

**Prerequisites:** JDK 17+ (tested with 24), MySQL 8, Tomcat 10.1, and Eclipse IDE for Enterprise Java and Web Developers.

### 8.1 Create the tables and demo data
Use **MySQL Workbench**: *File → Open SQL Script* → `sql/schema.sql` → ⚡ Execute, then the same for `sql/seed.sql`.

Or use the MySQL command line client:
```sql
source C:/meditrace/sql/schema.sql
source C:/meditrace/sql/seed.sql
```
(PowerShell has no `<` redirection, so use `source` or Workbench.)

> **Upgrading from Review 1:** Review 2 changes the schema (new `transaction_packs` table; new columns for receipts, signatures and keys). Stop Tomcat and run `schema.sql` and `seed.sql` again.

> **Resetting the demo data:** always **stop Tomcat first**, then run `schema.sql` **and** `seed.sql`, then start Tomcat. Re-running `schema.sql` while the app is running deletes the ledger underneath it. The dashboard then (correctly) shows a tamper alert, codes show *Not found* until `seed.sql` is loaded, and seeded rows stay *Waiting for miner*, because unsealed transactions are only queued at start-up.

### 8.2 Configure the database password
```powershell
copy src\main\resources\db.properties.example src\main\resources\db.properties
```
Edit `db.properties` and set `db.password=` to your MySQL root password. The file is in `.gitignore`, so it is never committed.

### 8.3 Build from the command line (optional)
```powershell
.\mvnw.cmd package          # Git Bash: ./mvnw package
```
This compiles the code, runs the tests and produces `target\meditrace.war`. You can copy that file into `C:\tomcat10\webapps\` and run `C:\tomcat10\bin\startup.bat`.

### 8.4 Tests, coverage and code style
```powershell
.\mvnw.cmd clean test       # 177 tests; Checkstyle runs first (warnings only)
```
- Test reports: `target\surefire-reports\`
- Coverage report: open `target\site\jacoco\index.html` in a browser (written by every `test` run)
- Checkstyle only: `.\mvnw.cmd checkstyle:check`
- CI: every push and pull request runs the same build on GitHub Actions (badge at the top). The coverage report is attached to each run as the `jacoco-report` artifact.

No MySQL is needed for the tests. Integration tests use an in-memory H2 database in MySQL mode, created from `src/test/resources/h2/schema.sql`.

### 8.5 Run in Eclipse with Tomcat
1. **File → Import → Maven → Existing Maven Projects** and choose the `meditrace` folder.
2. Right-click the project → **Maven → Update Project** (Alt+F5).
3. **Window → Show View → Servers**, then click *"create a new server"* → **Apache → Tomcat v10.1 Server**:
   - Installation directory: `C:\tomcat10`
   - JRE: your JDK
4. Right-click the server → **Add and Remove…** and add `meditrace`.
5. Start the server and open **http://localhost:8080/meditrace/**

## 9. Demo logins

All passwords are `demo1234`.

| Username | Role | Company |
|---|---|---|
| `xyzpharma` | Manufacturer | XYZ Pharma Pvt. Ltd., Baddi |
| `abcdist` | Distributor | ABC Distributors, Delhi |
| `sharmamed` | Pharmacy | Sharma Medicals, Ghaziabad |

**Demo codes for the verify page**

| Code | Shows |
|---|---|
| `MT-B1023-7F3A9C` | Genuine: Paracetamol 500 mg, MRP ₹25.00, full journey |
| `MT-B1023-2D81E4` | Possible fake: already sold in Ghaziabad |
| `MT-B0991-A96F09` | Genuine, but with a recall warning |
| `MT-B9999-000000` | Not found |
| `MT-B1024-CEC213` | Run `sql/demo_tamper.sql`, then scan again: **Tampered** |
| `MT-B1025-075FBB` | Genuine, "In transit to pharmacy" (a split consignment; each pack has its own route) |
| `MT-B1025-C4D7EE` | Genuine, still at the factory (only the registration step) |

Every seeded step shows **"Signed by …"**: `tools/SeedSigner` signed the demo records with each demo account's key.

**Review 2 walkthrough (about 5 minutes)**
1. Sign in as `xyzpharma`. Open batch **B1025 → QR labels** and press *Print labels* to see the print layout. Ship 2 packs of B1025 to ABC Distributors.
2. Sign in as `abcdist`. Confirm the incoming consignment, then ship 1 pack to Sharma Medicals.
3. Sign in as `sharmamed` and confirm both incoming B1025 consignments. Verify `MT-B1025-075FBB`: **Genuine**, with the factory, distributor and pharmacy steps each *Signed by …*.
4. Back on the pharmacy dashboard, sell `MT-B1025-075FBB` in *Ghaziabad*. Verify it once more: it now reads **Possible fake**, because a sold code should never be scanned as new stock. Fill in **Report this pack**.
5. Sign in as `xyzpharma`. The report is under **Open customer reports**; click *Investigate*.
6. Run `sql/demo_tamper.sql` and verify `MT-B1024-CEC213`: **Tampered**.

## 10. Review rubric map

| Rubric area | Where to look |
|---|---|
| **Problem understanding & design** | This README; `docs/` diagrams; `sql/schema.sql` (9 normalised tables, FKs, CHECKs); layered packages |
| **Core Java – OOP** | `model/User.java` (abstract, encapsulation) → `Manufacturer`, `Distributor`, `Pharmacy` (inheritance, overridden `getJourneyLabel()` / `canRegisterBatch()` = polymorphism); `Role` enum with fields; `UserFactory` |
| **Core Java – interfaces** | `blockchain/Hashable`, `blockchain/Verifiable` (implemented by `Block`, `Blockchain`, `Batch`, `Transaction`); `dao/GenericDAO<T, ID>` with default methods; `blockchain/LedgerGateway` |
| **Core Java – exceptions** | `exception/*`: checked `MediTraceException` hierarchy; SQL errors translated in `AbstractDAO`; `TamperDetectedException` thrown by `Blockchain.validate()` |
| **Core Java – collections & generics** | `List<Block>` + `Map<String, Block>` in `Blockchain`; `EnumMap` in `UserDAO.countByRole`; `ConcurrentHashMap` login lockout in `AuthService`; `LinkedHashSet` in `PackCodeGenerator`; generic `queryList` / `RowMapper<T>` |
| **Core Java – multithreading** | `blockchain/Miner` (`BlockingQueue`, producer-consumer, daemon thread); `Blockchain` `synchronized` methods; `blockchain/ChainValidator` (`ScheduledExecutorService`, `volatile`); `MinerTest` with 4 concurrent producers |
| **Modern Java** | records (`MiningTask`, `AuthService.FailedAttempts`), switch expressions, pattern-matching `instanceof`, lambdas, `Optional`, streams, `java.time` |
| **JDBC integration** | `util/DBConnection` (singleton, `db.properties`); `dao/AbstractDAO` (`PreparedStatement`, try-with-resources, generated keys); `PackDAO.insertAll` (JDBC batch); `BatchService.registerBatch` and `LedgerService.persist` (transactions with commit/rollback) |
| **Servlets & web integration** | `servlet/*` (GET/POST, PRG redirects, sessions, `changeSessionId`); `filter/AuthFilter` (RBAC, 403); `listener/AppContextListener`; `WEB-INF/web.xml` (filter order, JSP prelude, error pages); JSPs with JSTL + EL |
| **Testing** | 177 JUnit 5 + Mockito tests (`src/test/java`): services with mocked DAOs; DAOs on H2; servlets and filters with mocked requests; real-Miner end-to-end tamper and forgery tests; seed data test. JaCoCo report in `target/site/jacoco/`; Checkstyle 0 warnings |
| **Teamwork & collaboration** | One feature branch per part (`feature/handover-flow`, `feature/test-suite`, `feature/qr-labels`, `feature/report-fake`, `feature/rsa-signatures`, `feature/docs-seed`), each merged through a pull request; GitHub Actions CI on every push / PR; `CHANGELOG.md` |
| **Innovation** | RSA signatures that survive a re-mined chain; pack-level journeys sealed as `packsHash`; printable QR labels; "Report fake" tied to the suspicious scan |

## 11. Roadmap (next reviews)

Done in Review 2: QR labels, handovers in the UI, digital signatures and the Report fake form (see section 3).

- **Suspicious-scan heat-map**: a city map of Possible fake / Not found scans and reports, for regulators
- **WhatsApp verify**: send a pack code to a WhatsApp number and get the result back
- **Cold chain**: temperature logs for vaccines and insulin, sealed alongside handovers
- **Key management**: password change that re-encrypts the private key, and key rotation with a signed hand-over
- Hardening: a connection pool, CSRF tokens, pagination, HTTPS
