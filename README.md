# OOP Final Assignment

---

## Food Pantry Inventory & Demand Tracker — ScalaFX Application

---

## 1. Overview

This is a Scala 3 / ScalaFX desktop application built for a food pantry coordinator, addressing UN SDG 1 ("No Poverty"). It follows an MVC architecture, with one FXML view and one controller per tab, and persists data to an embedded Apache Derby database via ScalikeJDBC so no external database server is required. The app lets a coordinator log donated inventory and track expiring stock, register beneficiary households, capture their requests with an urgency level, and then generate a distribution plan that allocates available stock to requests while minimising wasted or expiring items. These four workflows map directly onto the app's four tabs:

| No. | Feature                                      | Tab |
|-----|----------------------------------------------|---|
| 1   | Inventory logging & expiry tracking          | Inventory |
| 2   | Beneficiary registration                     | Members |
| 3   | Request intake with urgency                  | Requests |
| 4   | Waste-minimising daily distribution planning | Distribution Planner |

---

## 2. Features

### Inventory (Inventory tab)
- Add, edit, and delete items, each with enumerated types category, measurement unit, storage location (Pantry / Freezer / Cooler), temperature zone (Room Temp / Frozen / Cold), quantity, unit cost, date received, and an optional expiration date.
- Form-level validation rejects negative quantities/costs and an expiration date set before the date received.
- Full-text search across items, a "view all" reset, and a dedicated "find items expiring within N days" lookup for handling soon-to-expire stock.
- Deleting an item is confirmed first and cascades so any requests and distribution orders referencing that item are removed along with it.

### Beneficiaries (Beneficiaries tab)
- Register a beneficiary as either an **Individual** (headcount fixed at 1) or a **Family** (requires at least one adult, plus an optional number of children, capped at 30 people combined) with a type toggle swaps the form fields shown accordingly.
- Captures name, address, and phone number, with the phone number validated as 7–20 digits (allowing `+`, `-`, spaces, and parentheses).
- Search, view all, edit, and delete existing beneficiary records.

### Requests (Requests tab)
- Create a request tied to one beneficiary, an urgency level (**Low / Medium / High**), and a request date, which cannot be set in the future.
- Items are chosen through a dual list where there's an "available items" list and a "selected items" list, with a live filter field to narrow the available side and a request must include at least one item.
- Search, view all, edit, and delete existing requests.

### Distribution Orders (Distribution Orders tab)
- Pick a date and auto-generate that day's distribution plan. The planner (`DistributionPlanner`) works through available, non-expired stock starting with items closest to their expiration date, and for each item splits the available quantity across the requests that asked for it with higher-urgency requests are served first, and when there isn't enough of an item to cover every request at a given urgency tier, the remaining quantity is divided proportionally by household headcount rather than first-come-first-served.
- Generated orders can be fine-tuned afterward so line items can be added or removed and quantities adjusted before saving.
- Search, view all, edit, and delete existing distribution orders.

### Project Structure 
```text
main/
├── resources/
│   ├── data/
│   │   ├── beneficiaries.csv                   # Sample beneficiary records (name, address, phone, family size) loaded by SampleLoader on first run
│   │   ├── inventory.csv                       # Sample pantry stock rows (name, brand, category, unit, location, temp, qty, cost, dates) loaded by SampleLoader
│   │   └── requests.csv                        # Sample beneficiary requests (item codes + urgency) loaded by SampleLoader
│   └── fxml/
│       ├── BeneficiariesTab.fxml               # UI layout for the Beneficiaries tab (table + form), bound to BeneficiariesController
│       ├── DistributionOrdersTab.fxml          # UI layout for generating/viewing distribution orders, bound to DistributionOrdersController
│       ├── InventoryTab.fxml                   # UI layout for managing pantry item stock, bound to InventoryController
│       ├── MainShell.fxml                      # Root window layout with the TabPane that includes all four tabs, bound to MainController
│       └── RequestsTab.fxml                    # UI layout for creating/managing beneficiary requests, bound to RequestsController
└── scala/
    ├── Main.scala                              # ScalaFX app entry point - initializes the Derby DB, loads sample data, launches MainShell.fxml
    ├── controller/
    │   ├── BeneficiariesController.scala       # CRUD UI logic for beneficiaries (Individual/Family) via BeneficiaryRepository
    │   ├── DistributionOrdersController.scala  # Generates daily distribution plans (via DistributionPlanner) and manages orders
    │   ├── InventoryController.scala           # CRUD UI logic for pantry items via ItemRepository
    │   ├── MainController.scala                # Coordinates the tab shell; refreshes Requests/DistributionOrders tabs on switch
    │   └── RequestsController.scala            # CRUD UI logic for beneficiary requests via RequestRepository
    └── model/
        ├── AllocatedItem.scala                 # Value object: one item code + quantity allocated within a DistributionOrder
        ├── Beneficiary.scala                   # Sealed domain hierarchy: abstract Beneficiary plus Individual and Family subtypes
        ├── BeneficiaryRepository.scala         # Derby-backed CRUD/search persistence for Beneficiary records
        ├── Category.scala                      # Enum of pantry item categories (Beverages, Frozen, Rice, etc.)
        ├── DatabaseInitializer.scala           # Creates the Derby schema (tables/sequences) on first run if not present
        ├── DistributionOrder.scala             # Domain case class for a finalized order linked to a request and its allocated items
        ├── DistributionOrderRepository.scala   # Derby-backed CRUD/search persistence for DistributionOrder + its item lines
        ├── DistributionPlanner.scala           # Matches pending requests to available stock and generates daily distribution orders
        ├── IdGenerator.scala                   # Generates unique, prefixed, zero-padded primary keys using Derby sequences
        ├── Item.scala                          # Domain class for a pantry item, with stock/expiry logic and cost kept in cents
        ├── ItemRepository.scala                # Derby-backed CRUD/search persistence for Item records
        ├── Location.scala                      # Enum of storage locations (Pantry, Freezer, Cooler)
        ├── MeasurementUnit.scala               # Enum of item measurement units (Bottle, Can, Piece, etc.)
        ├── Repository.scala                    # Generic CRUD trait (findAll/findById/save/delete/search) implemented by all repositories
        ├── Request.scala                       # Domain case class for a beneficiary's request for items at a given urgency
        ├── RequestRepository.scala             # Derby-backed CRUD/search persistence for Request records
        ├── SampleLoader.scala                  # Loads the bundled CSV sample data into the database on first run
        ├── Temperature.scala                   # Enum of storage temperature requirements (RoomTemp, Frozen, Cold)
        └── Urgency.scala                       # Enum of request urgency levels (Low/Medium/High) with a numeric rank
```
---

## 3. Summary of AI usage
AI (Claude and Gemini) was used throughout development of the persistence layer, controllers, views, and core algorithm, always as a drafting tool reviewed and corrected before acceptance. Work progressed in dependency order with DatabaseInitializer and IdGenerator (Derby schema, prefixed sequence-backed IDs), then the four repositories (Item, Beneficiary, Request, DistributionOrder), then the matching ScalaFX controllers and FXML views for each of the four tabs, then the DistributionPlanner allocation algorithm, then integration work (Main launcher, cross-tab data refresh, cascading deletes on foreign-key violations). Nearly every entry required a manual fix before acceptance ranging from compile errors (missing new, missing override, invalid parentheses on parameterless methods) to genuine design corrections (rejecting an AI-added enum that broke the stated class design, simplifying an overly complicated bug fix to a one-line change). Two entries (15, 16) originated from bugs found only by running the finished application, not from code review.

---

## 4. Prerequisites

- **JDK 17 or newer** (required by JavaFX 21)
- **sbt 1.9+** (the project pins `sbt.version = 1.9.8` via `project/build.properties`; sbt will fetch the matching launcher automatically)
- No separate database install is needed — the app uses an embedded Derby database that is created automatically on first run.

---

## 5. Setup

1. Download the project as a ZIP then unzip it so you have the project folder locally.
2. From the project root, do a one-time dependency fetch and compile check:
   ```bash
   sbt compile
   ```
   sbt will download Scala 3.3.8, ScalaFX, the platform-specific JavaFX modules, ScalikeJDBC, and the embedded Derby jars on the first run — this may take a few minutes.

---

## 6. Running the application

From the project root:

```bash
sbt run
```

This launches the JavaFX/ScalaFX UI (`run / fork := true` is set in `build.sbt`, so the app runs in its own JVM). On first launch, `Main` initializes the embedded Derby database — creating the `pantrydb` data folder, the ID sequences, and all tables — before showing the main window, so the very first startup may take a moment longer than subsequent ones.

### Building a standalone jar (optional)

To package a runnable fat jar with `sbt-assembly`:

```bash
sbt assembly
```

The resulting jar is written under `target/scala-3.3.8/` and can be run with:

```bash
java -jar target/scala-3.3.8/<jar-name>.jar
```

---

## 7. Third-party licenses

This project depends on several open-source libraries. See [citations.md](docs/citations.md) for the full list and their licenses.

---
