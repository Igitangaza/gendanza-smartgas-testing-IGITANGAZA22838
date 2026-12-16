# GENDANZA SmartGas — Software Testing Project

**Student:** IGITANGAZA EDDY SAMUEL (22838) — AUCA, Software Testing
**System:** GENDANZA SmartGas 1.0, the Business Process Automation System (BPAS) for GENDANZA Ltd (LPG distributor, Kigali)
**Spec:** IEEE SRS, section 4 (5 functional requirements, 20 sub-requirements)

Java 17 · Maven · JUnit 5 · Mockito 5 · JaCoCo · Microsoft SQL Server

## Design rule (from the SRS)

| SRS level | Code | Test level |
|---|---|---|
| Functional requirement FR-xx | one **class** | **Integration test** IT-xx |
| Sub-functional requirement SFR-xx.x | one **method** | **Unit test** UT-xx.x |

5 FRs → 5 service classes → 5 integration test classes.
20 SFRs → 20 methods → 20 unit tests (UT-04.5 is split into a and b).

## Database (Microsoft SQL Server)

The console app and the desktop window both save everything in **Microsoft SQL Server**, in a database called **`GendanzaSmartGas`**. The app creates the database and its tables the first time it runs, and adds the starting stock. Close the app, open it again, and the data is still there. The connection settings are in **`database.properties`** (copy it from `database.properties.example`). Maven downloads Microsoft's `mssql-jdbc` driver.

| Table | What it holds |
|---|---|
| `customers` | id, name, phone (unique), distance_km |
| `cylinders` | serial, size_kg, last_inspection (DATE), status |
| `orders` | id, customer_id → customers, size_kg, quantity, total_rwf (BIGINT), order_date (DATE), status |
| `order_cylinders` | which cylinders each order reserved (order_id → orders, serial → cylinders) |
| `payments` | order_id → orders, method (MOMO/CASH), amount_rwf, phone |

Code: `repository/Database.java` (connects, creates the database and tables) and `DbCustomerRepository`, `DbOrderRepository`, `DbCylinderRepository`. They implement the same repository interfaces as the in-memory versions, so the 5 service classes did not change. The unit tests keep using the fast in-memory versions. **IT-DB** (`DatabaseIntegrationTest`) runs the real services on a separate test database (`GendanzaSmartGas_Test`), disconnects, connects again and checks that everything was saved. If SQL Server is not running, IT-DB is **skipped** with a message instead of failing.

### Set up SQL Server on the Mac (one time)

SQL Server runs in Docker. On an Apple Silicon Mac (M1/M2) it runs through Rosetta.

1. Install Rosetta: `softwareupdate --install-rosetta --agree-to-license`
2. Install **Docker Desktop for Mac (Apple Silicon)** and open it. In Settings → General, turn on **"Use Rosetta for x86_64/amd64 emulation on Apple Silicon"**, then Apply & restart.
3. Create and start SQL Server (one line):
   ```bash
   docker run --platform linux/amd64 -e "ACCEPT_EULA=Y" -e "MSSQL_SA_PASSWORD=<your-password>" -p 1433:1433 --name smartgas-sql -d mcr.microsoft.com/mssql/server:2022-latest
   ```
4. Copy `database.properties.example` to `database.properties` and write the same password in `db.password`. This file is ignored by Git, so the password is never published.
5. Wait about 30 seconds the first time, then run the app or `mvn test`.

After a restart of the Mac, start it again with `docker start smartgas-sql` (or press ▶ next to it in Docker Desktop).
To look at the tables, use the **SQL Server (mssql)** extension in VS Code: server `localhost`, user `sa`, the password you chose, and tick "trust server certificate".

## Results (last run)

- **27 test methods: 21 unit + 6 integration (one per FR, plus IT-DB for the database).** UT-04.5 has two methods (valid payments and refused payments).
- **64 test runs passed, 0 failed.** A parameterized test runs once per data row, and each row is one partition or one boundary value. Duplicate cases were removed: each partition has only one test case.
- **Branch coverage:** 92.1% on the service package (NFR-07 needs ≥ 85%) and 100% on `BillingService` (NFR-07 needs 100%).
- **Line coverage:** 96.5% on the service package.

- **System tests (16/12/2026):** ST-01 to ST-06, run by hand on the console and the desktop window, all passed.
- **Planned test cases:** 50 (21 unit, 12 functional, 6 integration, 6 system, 5 regression), all passed.

The outputs and the screenshots (EV-01 to EV-13) are in `test-results/`. Real phone numbers are hidden in the screenshots.

## Project layout

```
src/main/java/rw/gendanza/smartgas/
  Main.java                    console menu (SRS 3.1)
  ui/DesktopApp.java           desktop window (Java Swing) using the same services
  model/                       Customer, Order, OrderStatus, Cylinder, CylinderSize, Payment ...
  repository/                  repository interfaces, SQL Server versions Db* (used by the apps) + in-memory versions (used by unit tests)
  payment/                     PaymentGateway (MoMo) + FakeMoMoGateway
  service/                     the 5 FR classes
src/test/java/rw/gendanza/smartgas/
  unit/                        5 unit-test classes (one per service, one test per method)
  integration/                 5 FR integration tests + DatabaseIntegrationTest (IT-DB) + SmartGasSystem
```

## Traceability: requirement → code → test

| FR / SFR | Class.method() | Test | Main techniques |
|---|---|---|---|
| **FR-01** Customer Management | `CustomerService` | **IT-01** CustomerManagementIntegrationTest | end-to-end flow |
| SFR-01.1 name 2–50 letters | `validateName()` | UT-01.1 | EP + BVA (1, 2, 50, 51 letters) |
| SFR-01.2 phone 078/079/072/073 | `validatePhone()` | UT-01.2 | EP (prefix, length, letters) |
| SFR-01.3 register, unique phone | `register()` | UT-01.3 | positive / negative |
| SFR-01.4 purchase history | `getPurchaseHistory()` | UT-01.4 | ordering, empty, unknown |
| **FR-02** Order Management | `OrderService` | **IT-02** OrderManagementIntegrationTest (+ NFR-01, SAF-02) | flow + timing |
| SFR-02.1 size 6/12/15, qty 1–50 | `validateOrder()` | UT-02.1 | BVA decision table |
| SFR-02.2 place order (PENDING) | `placeOrder()` | UT-02.2 | Mockito mocks, SAF-02 |
| SFR-02.3 valid status changes | `changeStatus()` | UT-02.3 | state-transition testing |
| SFR-02.4 cancel PENDING/CONFIRMED | `cancelOrder()` | UT-02.4 | state-transition testing |
| **FR-03** Inventory Tracking | `InventoryService` | **IT-03** InventoryTrackingIntegrationTest | flow |
| SFR-03.1 available stock | `availableStock()` | UT-03.1 | EP (status), SAF-01 |
| SFR-03.2 reserve / refuse | `reserve()` | UT-03.2 | BVA (stock, stock+1) |
| SFR-03.3 restock 1–500 | `restock()` | UT-03.3 | BVA (0, 1, 500, 501) |
| SFR-03.4 low stock < 20 | `isLowStock()` | UT-03.4 | BVA (19, 20, 21) |
| **FR-04** Billing and Payments | `BillingService` | **IT-04** BillingPaymentsIntegrationTest | MoMo mock, SEC-01 |
| SFR-04.1 subtotal | `subtotal()` | UT-04.1 | EP |
| SFR-04.2 5% from 10 cylinders | `applyBulkDiscount()` | UT-04.2 | BVA (9, 10, 11) |
| SFR-04.3 fee 1,000, free from 100,000 | `deliveryFee()` | UT-04.3 | BVA (99,999 / 100,000) |
| SFR-04.4 total | `calculateTotal()` | UT-04.4 | decision table (4 rules) |
| SFR-04.5 MoMo / cash payment | `processPayment()` | UT-04.5a/b | Mockito stub + verify, 100% branches |
| **FR-05** Safety Compliance | `ComplianceService` | **IT-05** SafetyComplianceIntegrationTest | SAF-01 |
| SFR-05.1 next = last + 12 months | `nextInspectionDate()` | UT-05.1 | normal date + leap day |
| SFR-05.2 overdue after due date | `isOverdue()` | UT-05.2 | BVA (due −1, due, due +1) |
| SFR-05.3 block overdue | `blockOverdue()` | UT-05.3 | EP (status) |

**Unit vs integration:** for `OrderService`, the unit tests replace the other services with Mockito mocks, so each method is tested on its own. The integration tests use `SmartGasSystem`, which wires the **real** services together. In those tests only the external MoMo gateway is mocked.

## How to run it (VS Code on the Mac)

```bash
cd "gendanza-smartgas-testing"
mvn test              # runs all 27 tests (64 runs) + writes the coverage report
mvn verify            # also checks the NFR-07 coverage limits (fails the build if they are not met)
mvn -q compile exec:java     # runs the console app
```

- **Desktop window:** open `ui/DesktopApp.java` in VS Code and click **Run** above `main`.
- The coverage report is at `target/site/jacoco/index.html`.
- In VS Code, open this folder and use the **Testing** panel (flask icon) to run single tests.
- For a MoMo decline demo in the console app, pay with a phone number that ends in `0000`.


**Scope:** Delivery Scheduling and Reporting were removed from release 1.0 to keep the project small. Orders are moved to DISPATCHED/DELIVERED with menu option 4 (Change status).

**Desktop version:** `ui/DesktopApp.java` shows the same 5 services in a window with 3 tabs (Customers, Orders & Payments, Stock & Safety). In VS Code, open the file and click **Run** above `main`. It only displays the services; all business rules are in the tested service classes.
