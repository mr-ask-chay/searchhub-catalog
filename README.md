# SearchHub Catalog

Product search API and React UI built with Spring Boot 3 (Java 17), MongoDB, React, Vite, and Bootstrap.

## Scope Note
Per the assignment instructions, login, authentication, admin features, and deployment are out of scope for this version. The focus is on the product search API (`GET /api/products/search`), MongoDB indexing and pagination, strict input validation, a responsive React search UI, and automated backend and frontend tests.

## Prerequisites
- **Docker** (to run MongoDB)
- **Java 17+** and **Maven**
- **Node.js `^20.19.0 || >=22.12.0`** (required by Vite `8.4.4`) and **npm**

## How to Run

### 1. Start MongoDB
From the repository root:
```bash
docker compose up -d
```

### 2. Start the Backend (http://localhost:8080)
```bash
cd backend
mvn spring-boot:run
```
On first startup, `DataSeeder` seeds the 7 deterministic fixtures (`FIX-001`–`FIX-007`) plus 50,000 generated items (`50,007` total; `50,006` active) into the `catalog.products` collection.

### 3. Start the Frontend (http://localhost:5173)
Open a new terminal from the repository root:
```bash
cd frontend
npm ci
npm run dev
```
The Vite dev server proxies `/api` requests to `http://localhost:8080`.

### 4. Run Tests
With MongoDB running:
```bash
cd backend
mvn test
```

Frontend unit/component tests (Vitest + React Testing Library):
```bash
cd frontend
npm test
```

## Example API Request
```bash
curl "http://localhost:8080/api/products/search?q=alpha&category=TOOLS&page=0&size=2"
```

## What Was Tested
Automated backend integration tests (`ProductSearchIntegrationTest`, **7/7 passing**) cover:
- **A3:** Trimmed, case-insensitive prefix search (`q=" ALPHA "`, `category=TOOLS`) returns `FIX-001`, `FIX-002`, `FIX-003` in deterministic order and excludes inactive `FIX-004`.
- **A4:** Regex metacharacters are matched literally (`q="A+B"` returns only `FIX-005`; `q=".*"` returns 0 items).
- **A5:** Category filtering (`OFFICE` + `alpha` returns `FIX-007`) and invalid category (`TO`) returning `400 Bad Request`.
- **A6:** Pagination boundaries (`size=2`, `page=0`, `page=1`, and out-of-range valid `page=2` preserving `total=3` and `totalPages=2`).
- **A7 & F1:** Invalid parameters (`page=""`, `size=""`, `page=-1`, `page=1001`, `size=0`, `size=101`, non-numeric `size`, integer overflow, and `q` length > 80) returning `400 Bad Request`; omitted `page`/`size` defaulting to `0`/`20`; valid upper limits (`page=1000`, `size=100`) returning `200 OK`.
- **F2:** Strict assertion that response items expose only the 4 public DTO keys (`id`, `name`, `category`, `priceCents`) and never leak internal fields (`active`, `nameKey`).

Automated frontend tests (`src/App.test.tsx`, **3/3 passing** via `npm test`) cover:
- Filter reset to page `0` on category change and pagination via **Next**.
- Clearing the previous result count badge when a subsequent search returns `HTTP 500`.
- `AbortController` cancellation of stale in-flight requests when filters change quickly.

Manually verified in the browser:
- 300ms debounced search input.
- USD price formatting, Previous/Next controls (including disabling **Next** at the API cap of `page=1000` with a prompt to narrow the search), and loading/empty/error states.

## Query Execution Plans (D1)

Captured via `mongosh` `explain("executionStats")` against the seeded `catalog.products` collection:

| Query | Winning Index | Stage | Blocking Sort | Keys Examined | Docs Examined | Returned | Time |
| :--- | :--- | :--- | :--- | ---: | ---: | ---: | ---: |
| `q=item` (all categories) | `idx_active_nameKey_id` | `IXSCAN` → `FETCH` → `LIMIT` | No | 20 | 20 | 20 | 1 ms |
| `q=item&category=TOOLS` | `idx_active_category_nameKey_id` | `IXSCAN` → `FETCH` → `LIMIT` | No | 20 | 20 | 20 | 0 ms |

Both queries use index bounds `["item", "iten")` on `nameKey` with no `COLLSCAN` or in-memory `SORT` stage.

## Performance Benchmarks (G1, G2)

- **Environment:** Windows 11, Java 21.0.8, Spring Boot 3.3.5, MongoDB 7 (Docker)
- **Protocol:** Verified expected counts first; 5 warmup requests + 60 sequential requests, repeated 3 times per case.

| Case | Expected Total / Rows | Run 1 (med / p95 / max) | Run 2 (med / p95 / max) | Run 3 (med / p95 / max) |
| :--- | :--- | :--- | :--- | :--- |
| `item` (0/20) | 50,000 / 20 | 53.88 / 71.36 / 156.28 ms | 51.18 / 82.63 / 161.67 ms | 53.38 / 108.41 / 164.16 ms |
| `item + TOOLS` (0/20) | 16,666 / 20 | 24.04 / 34.59 / 42.06 ms | 23.49 / 27.66 / 36.78 ms | 23.17 / 27.12 / 35.04 ms |
| `All active` (0/100) | 50,006 / 100 | 32.29 / 36.59 / 43.96 ms | 32.06 / 37.17 / 51.96 ms | 33.41 / 75.02 / 186.81 ms |
| `All active` (1000/100) | 50,006 / 0 | 60.59 / 111.66 / 189.64 ms | 58.89 / 78.19 / 144.22 ms | 58.81 / 71.91 / 101.08 ms |

All p95 latencies are well under the 200 ms diagnostic target.

## Scaling Trade-offs & Mitigations (I2)

- **Deep offset pagination:** The deepest allowed request (`page=1000&size=100`) skips 100,000 index entries even when returning 0 rows. Bypassing the `find` query when `offset >= total` avoids the unnecessary page read, though the `count` query still executes and concurrent writes between `count` and `find` can cause slight drift.
- **UI cap:** The frontend caps the **Next** button at `page=1000` (matching the API limit) and prompts the user to narrow the search.
- **Future mitigation:** Switching from offset (`skip/limit`) to cursor-based pagination (using `(nameKey, _id)` as the cursor) eliminates deep-skip overhead at the trade-off of losing arbitrary random page jumping.

## How AI-Generated Work Was Verified
- Provided the exact Greenfield search requirements and out-of-scope rules upfront before scaffolding code.
- Audited query construction manually to confirm literal prefix escaping with `Pattern.quote(...)` rather than raw regex concatenation.
- Verified both compound MongoDB indexes (`idx_active_nameKey_id` and `idx_active_category_nameKey_id`) via `explain("executionStats")` with zero blocking sort.
- Ran `mvn test` (7/7 passing) against live MongoDB, `npm test` (3/3 passing) in the frontend, and benchmarked the API responses end-to-end.