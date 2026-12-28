import { useMemo, useState } from 'react';

/**
 * Reusable table.
 *
 * Client-side mode:
 *   <DataTable columns={...} rows={data} serverSide={false} />
 *
 * Server-side mode:
 *   parent passes rows = current page content, total, page, size, sort, filter
 *   and callbacks. DataTable does not sort/filter locally in that mode.
 */
export default function DataTable({
  columns,
  rows = [],
  loading = false,
  serverSide = false,
  total,
  page = 0,
  size = 10,
  sort = '',
  filter = '',
  onPageChange,
  onSizeChange,
  onSortChange,
  onFilterChange,
}) {
  const [localFilter, setLocalFilter] = useState('');
  const [localSortField, setLocalSortField] = useState('');
  const [localSortDir, setLocalSortDir] = useState('asc');
  const [localPage, setLocalPage] = useState(0);
  const [localSize, setLocalSize] = useState(size || 10);

  const activeFilter = serverSide ? filter : localFilter;
  const activePage = serverSide ? page : localPage;
  const activeSize = serverSide ? size : localSize;

  const handleFilterChange = (value) => {
    if (serverSide) {
      onFilterChange && onFilterChange(value);
    } else {
      setLocalFilter(value);
      setLocalPage(0);
    }
  };

  const handleSort = (field) => {
    if (serverSide) {
      const [curField, curDir] = (sort || '').split(',');
      const nextDir = curField === field && curDir === 'desc' ? 'asc' : 'desc';
      onSortChange && onSortChange(`${field},${nextDir}`);
    } else {
      if (localSortField === field) {
        setLocalSortDir(localSortDir === 'asc' ? 'desc' : 'asc');
      } else {
        setLocalSortField(field);
        setLocalSortDir('asc');
      }
      setLocalPage(0);
    }
  };

  const processedRows = useMemo(() => {
    if (serverSide) return rows;

    let list = [...rows];

    if (activeFilter.trim()) {
      const q = activeFilter.trim().toLowerCase();
      list = list.filter((r) =>
        columns.some((c) => String(r[c.key] ?? '').toLowerCase().includes(q))
      );
    }

    if (localSortField) {
      list.sort((a, b) => {
        const av = a[localSortField];
        const bv = b[localSortField];
        if (av == null && bv == null) return 0;
        if (av == null) return 1;
        if (bv == null) return -1;
        if (av < bv) return localSortDir === 'asc' ? -1 : 1;
        if (av > bv) return localSortDir === 'asc' ? 1 : -1;
        return 0;
      });
    }

    return list;
  }, [rows, columns, activeFilter, localSortField, localSortDir, serverSide]);

  const totalCount = serverSide ? (total ?? rows.length) : processedRows.length;
  const totalPages = Math.max(1, Math.ceil(totalCount / activeSize));

  const visibleRows = useMemo(() => {
    if (serverSide) return processedRows;
    const start = activePage * activeSize;
    return processedRows.slice(start, start + activeSize);
  }, [processedRows, activePage, activeSize, serverSide]);

  const changePage = (next) => {
    if (serverSide) {
      onPageChange && onPageChange(next);
    } else {
      setLocalPage(next);
    }
  };

  const changeSize = (next) => {
    if (serverSide) {
      onSizeChange && onSizeChange(next);
    } else {
      setLocalSize(next);
      setLocalPage(0);
    }
  };

  const getSortIndicator = (field) => {
    if (serverSide) {
      const [curField, curDir] = (sort || '').split(',');
      if (curField === field) return curDir === 'asc' ? ' ▲' : ' ▼';
    } else if (localSortField === field) {
      return localSortDir === 'asc' ? ' ▲' : ' ▼';
    }
    return '';
  };

  return (
    <div className="space-y-4">
      <div className="flex justify-end">
        <input
          value={activeFilter}
          onChange={(e) => handleFilterChange(e.target.value)}
          placeholder="Search..."
          className="bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white text-sm"
        />
      </div>

      <div className="bg-brand-panel rounded border border-slate-700 overflow-hidden">
        <table className="w-full text-sm text-slate-300">
          <thead className="bg-slate-800 text-xs uppercase text-slate-400">
            <tr>
              {columns.map((c) => (
                <th
                  key={c.key}
                  className={`px-4 py-3 ${c.sortable ? 'cursor-pointer select-none' : ''} ${c.alignRight ? 'text-right' : ''}`}
                  onClick={() => c.sortable && handleSort(c.key)}
                >
                  {c.label}
                  {c.sortable && getSortIndicator(c.key)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-700">
            {loading ? (
              <tr>
                <td colSpan={columns.length} className="px-4 py-6 text-center">Loading...</td>
              </tr>
            ) : visibleRows.length === 0 ? (
              <tr>
                <td colSpan={columns.length} className="px-4 py-6 text-center">No data</td>
              </tr>
            ) : visibleRows.map((r, idx) => (
              <tr key={r.id ?? idx}>
                {columns.map((c) => (
                  <td
                    key={c.key}
                    className={`px-4 py-2 ${c.alignRight ? 'text-right' : ''}`}
                  >
                    {c.render ? c.render(r) : r[c.key]}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="flex items-center gap-4 text-sm text-slate-400">
        <button
          disabled={activePage === 0}
          onClick={() => changePage(activePage - 1)}
          className="px-3 py-1 bg-slate-800 rounded disabled:opacity-40"
        >
          Prev
        </button>

        <span>Page {activePage + 1} of {totalPages}</span>

        <button
          disabled={activePage + 1 >= totalPages}
          onClick={() => changePage(activePage + 1)}
          className="px-3 py-1 bg-slate-800 rounded disabled:opacity-40"
        >
          Next
        </button>

        <select
          value={activeSize}
          onChange={(e) => changeSize(Number(e.target.value))}
          className="bg-slate-800 rounded px-2 py-1"
        >
          <option value={10}>10</option>
          <option value={20}>20</option>
          <option value={50}>50</option>
        </select>

        <span>Total {totalCount}</span>
      </div>
    </div>
  );
}