# SearchHub Catalog

Product search API and React UI built with Spring Boot 3 (Java 17), MongoDB, React, Vite, and Bootstrap.

## Scope Note
Per the assignment instructions, login, authentication, admin features, and deployment are out of scope for this version. The focus is on the product search API (`GET /api/products/search`), MongoDB indexing and pagination, strict input validation, a responsive React search UI, and integration tests.

## Prerequisites
- **Docker** (to run MongoDB)
- **Java 17+** and **Maven**
- **Node.js 18+** and **npm**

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
On first startup, `DataSeeder` seeds the 7 deterministic fixtures (`FIX-001`–`FIX-007`) plus 50,000 generated items (`50,007` total) into the `catalog.products` collection.

### 3. Start the Frontend (http://localhost:5173)
Open a new terminal from the repository root:
```bash
cd frontend
npm install
npm run dev
```
The Vite dev server proxies `/api` requests to `http://localhost:8080`.

### 4. Run Tests
With MongoDB running:
```bash
cd backend
mvn test
```

## Example API Request
```bash
curl "http://localhost:8080/api/products/search?q=alpha&category=TOOLS&page=0&size=2"
```

## What Was Tested
Automated integration tests (`ProductSearchIntegrationTest`, 5/5 passing) cover:
- **A3:** Trimmed, case-insensitive prefix search (`q=" ALPHA "`, `category=TOOLS`) returns `FIX-001`, `FIX-002`, `FIX-003` in deterministic order and excludes inactive `FIX-004`.
- **A4:** Regex metacharacters are matched literally (`q="A+B"` returns only `FIX-005`; `q=".*"` returns 0 items).
- **A5:** Category filtering (`OFFICE` + `alpha` returns `FIX-007`) and invalid category (`TO`) returning `400 Bad Request`.
- **A6:** Pagination boundaries (`size=2`, `page=0`, `page=1`, and out-of-range valid `page=2` preserving `total=3` and `totalPages=2`).
- **A7:** Invalid parameters (`page=-1`, `page=1001`, `size=0`, `size=101`, non-numeric `size`, and `q` length > 80) returning `400 Bad Request`.

Manually verified in the browser:
- 300ms debounced search input and `AbortController` cancellation of stale requests.
- Resetting pagination to page `0` when search query or category changes.
- USD price formatting, Previous/Next controls, and loading/empty/error states.

## How AI-Generated Work Was Verified
- Provided the exact Greenfield search requirements and out-of-scope rules upfront before scaffolding code.
- Audited query construction manually to confirm literal prefix escaping with `Pattern.quote(...)` rather than raw regex concatenation.
- Verified the compound MongoDB indexes (`active/nameKey/_id` and `active/category/nameKey/_id`) match the filter and deterministic sort order.
- Ran `mvn test` against live MongoDB and manually tested the API responses and React UI end-to-end.