import '@testing-library/jest-dom/vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi, describe, it, expect, beforeEach } from 'vitest';
import App from './App';

function mockJsonResponse(body: unknown, status = 200) {
  return Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(body),
  } as Response);
}

describe('SearchHub Catalog App', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('resets to page 0 on filter change and supports pagination', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = new URL(String(input), 'http://localhost');
      const page = Number(url.searchParams.get('page') ?? 0);
      const category = url.searchParams.get('category') ?? '';

      return mockJsonResponse({
        items: [
          {
            id: `FIX-${page}-${category || 'ALL'}`,
            name: `Item Page ${page}`,
            category: category || 'TOOLS',
            priceCents: 1000,
          },
        ],
        page,
        size: 10,
        total: 30,
        totalPages: 3,
      });
    });

    const user = userEvent.setup();
    render(<App />);

    expect(await screen.findByText('Item Page 0')).toBeInTheDocument();
    expect(screen.getByText('30 results')).toBeInTheDocument();

    // Advance to page 2 (index 1)
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Item Page 1')).toBeInTheDocument();

    // Change category -> resets page back to 0
    await user.selectOptions(screen.getByLabelText('Category'), 'TOOLS');
    await waitFor(() => {
      const lastUrl = new URL(String(fetchMock.mock.calls.at(-1)?.[0]), 'http://localhost');
      expect(lastUrl.searchParams.get('category')).toBe('TOOLS');
      expect(lastUrl.searchParams.get('page')).toBe('0');
    });
  });

  it('clears the previous total count when a subsequent search returns 500', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockImplementationOnce(() =>
        mockJsonResponse({
          items: [{ id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 }],
          page: 0,
          size: 10,
          total: 42,
          totalPages: 5,
        })
      )
      .mockImplementationOnce(() =>
        mockJsonResponse({ error: 'Internal server error' }, 500)
      );

    const user = userEvent.setup();
    render(<App />);

    expect(await screen.findByText('42 results')).toBeInTheDocument();

    // Trigger a new request that fails with 500
    await user.selectOptions(screen.getByLabelText('Category'), 'OFFICE');

    expect(await screen.findByRole('alert')).toHaveTextContent('Internal server error');
    expect(screen.queryByText('42 results')).not.toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('aborts stale requests when filters change quickly', async () => {
    const signals: AbortSignal[] = [];
    vi.spyOn(globalThis, 'fetch').mockImplementation((_input, init) => {
      if (init?.signal) {
        signals.push(init.signal);
      }
      return mockJsonResponse({
        items: [],
        page: 0,
        size: 10,
        total: 0,
        totalPages: 0,
      });
    });

    const user = userEvent.setup();
    render(<App />);

    await waitFor(() => expect(signals.length).toBeGreaterThanOrEqual(1));
    const firstSignal = signals[0];

    await user.selectOptions(screen.getByLabelText('Category'), 'ELECTRONICS');
    await waitFor(() => expect(firstSignal.aborted).toBe(true));
  });
});