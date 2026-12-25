import { useEffect, useState } from 'react';

type Category = '' | 'TOOLS' | 'OFFICE' | 'ELECTRONICS';

interface ProductDto {
  id: string;
  name: string;
  category: Exclude<Category, ''>;
  priceCents: number;
}

interface SearchResponse {
  items: ProductDto[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
}

const PAGE_SIZE = 10;
const MAX_PAGE_INDEX = 1000;

function formatUsd(priceCents: number): string {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
  }).format(priceCents / 100);
}

export default function App() {
  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [category, setCategory] = useState<Category>('');
  const [page, setPage] = useState(0);

  const [data, setData] = useState<SearchResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Debounce search input by 300ms and reset to page 0 only when query actually changes
  useEffect(() => {
    if (queryInput === debouncedQuery) return;
    const timer = setTimeout(() => {
      setDebouncedQuery(queryInput);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [queryInput, debouncedQuery]);

  // Fetch products with AbortController to prevent stale responses
  useEffect(() => {
    const controller = new AbortController();

    async function fetchProducts() {
      setLoading(true);
      setError(null);
      try {
        const params = new URLSearchParams({
          q: debouncedQuery,
          category,
          page: String(page),
          size: String(PAGE_SIZE),
        });

        const res = await fetch(`/api/products/search?${params.toString()}`, {
          signal: controller.signal,
        });

        if (!res.ok) {
          const body = await res.json().catch(() => null);
          throw new Error(body?.error || `Request failed with status ${res.status}`);
        }

        const json: SearchResponse = await res.json();
        setData(json);
      } catch (err: any) {
        if (err?.name === 'AbortError') return;
        setData(null);
        setError(err?.message || 'Failed to load products.');
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    fetchProducts();
    return () => controller.abort();
  }, [debouncedQuery, category, page]);

  const handleCategoryChange = (value: Category) => {
    setCategory(value);
    setPage(0);
  };

  const maxAccessiblePage = data ? Math.min(data.totalPages - 1, MAX_PAGE_INDEX) : 0;
  const hitPageCap = Boolean(
    data && data.totalPages - 1 > MAX_PAGE_INDEX && page >= MAX_PAGE_INDEX
  );

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <div>
          <h1 className="h3 mb-1">SearchHub Catalog</h1>
          <p className="text-muted mb-0">Fast prefix search across active products</p>
        </div>
        {data && !loading && !error && (
          <span className="badge text-bg-secondary fs-6">
            {data.total.toLocaleString()} result{data.total === 1 ? '' : 's'}
          </span>
        )}
      </div>

      <form
        className="row g-3 mb-4"
        onSubmit={(e) => e.preventDefault()}
        aria-label="Product search filters"
      >
        <div className="col-md-7">
          <label htmlFor="product-search" className="form-label">
            Product name prefix
          </label>
          <input
            id="product-search"
            type="search"
            className="form-control"
            placeholder="e.g. alpha, a+b, item 1"
            value={queryInput}
            onChange={(e) => setQueryInput(e.target.value)}
            maxLength={80}
          />
        </div>

        <div className="col-md-5">
          <label htmlFor="category-filter" className="form-label">
            Category
          </label>
          <select
            id="category-filter"
            className="form-select"
            value={category}
            onChange={(e) => handleCategoryChange(e.target.value as Category)}
          >
            <option value="">All Categories</option>
            <option value="TOOLS">TOOLS</option>
            <option value="OFFICE">OFFICE</option>
            <option value="ELECTRONICS">ELECTRONICS</option>
          </select>
        </div>
      </form>

      {error && (
        <div className="alert alert-danger" role="alert">
          {error}
        </div>
      )}

      {loading && (
        <div className="d-flex align-items-center gap-2 text-muted my-4" role="status">
          <div className="spinner-border spinner-border-sm" aria-hidden="true" />
          <span>Searching catalog...</span>
        </div>
      )}

      {!loading && !error && data && data.items.length === 0 && (
        <div className="alert alert-light border text-center py-5">
          No active products match your search criteria.
        </div>
      )}

      {!loading && !error && data && data.items.length > 0 && (
        <>
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Name</th>
                  <th scope="col">Category</th>
                  <th scope="col" className="text-end">Price</th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((item) => (
                  <tr key={item.id}>
                    <td className="font-monospace small">{item.id}</td>
                    <td className="fw-medium">{item.name}</td>
                    <td>
                      <span className="badge text-bg-light border">{item.category}</span>
                    </td>
                    <td className="text-end">{formatUsd(item.priceCents)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <nav
            className="d-flex justify-content-between align-items-center mt-3"
            aria-label="Pagination"
          >
            <button
              type="button"
              className="btn btn-outline-primary"
              disabled={page <= 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
            >
              Previous
            </button>

            <span className="text-muted">
              Page {data.totalPages === 0 ? 0 : data.page + 1} of {data.totalPages}
            </span>

            <button
              type="button"
              className="btn btn-outline-primary"
              disabled={data.totalPages === 0 || page >= maxAccessiblePage}
              onClick={() => setPage((p) => Math.min(maxAccessiblePage, p + 1))}
            >
              Next
            </button>
          </nav>

          {hitPageCap && (
            <div className="alert alert-warning mt-3 mb-0 py-2 small" role="status">
              Maximum browsable page reached (page {MAX_PAGE_INDEX + 1}). Please narrow your search to view more results.
            </div>
          )}
        </>
      )}
    </div>
  );
}