import './MinimalsTable.css';

import { usePageSearch } from 'src/components/search/PageSearchContext';
import { Children, Fragment, useState, cloneElement, isValidElement } from 'react';
import {
  Box,
  Table,
  Checkbox,
  TableRow,
  TableCell,
  TableBody,
  TableContainer,
  TableSortLabel,
  TablePagination,
} from '@mui/material';

function textOf(node) {
  if (node == null || typeof node === 'boolean') return '';
  if (typeof node === 'string' || typeof node === 'number') return String(node);
  if (Array.isArray(node)) return node.map(textOf).join(' ');
  return isValidElement(node)
    ? textOf(node.props.label ?? node.props.children ?? node.props.value)
    : '';
}

export function MinimalsTable({
  children,
  toolbar,
  statusColumn,
  showSearch = true,
  emptyMessage = 'No records found.',
  ...props
}) {
  const { query: search } = usePageSearch();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(5);
  const [sort, setSort] = useState({ column: 0, direction: 'asc' });
  const [selected, setSelected] = useState([]);
  const sections = Children.toArray(children);
  const head =
    sections.find(
      (section) => section.type?.muiName === 'TableHead' || section.type?.name === 'TableHead'
    ) ?? sections[0];
  const body = sections[1];
  const rows = Children.toArray(body?.props.children);
  const flatten = (nodes) =>
    Children.toArray(nodes).flatMap((node) =>
      node.type === Fragment ? flatten(node.props.children) : [node]
    );
  const cellsOf = (row) => flatten(row.props.children);
  const headerRow = Children.toArray(head?.props.children)[0];
  const filtered = rows.filter(
    (row) => textOf(row).toLowerCase().includes(search.trim().toLowerCase())
  );
  filtered.sort(
    (a, b) =>
      textOf(cellsOf(a)[sort.column]).localeCompare(textOf(cellsOf(b)[sort.column]), undefined, {
        numeric: true,
      }) * (sort.direction === 'asc' ? 1 : -1)
  );
  const safePage = Math.min(page, Math.max(0, Math.ceil(filtered.length / size) - 1));
  const visible = filtered.slice(safePage * size, (safePage + 1) * size);
  const allSelected = visible.length > 0 && visible.every((row) => selected.includes(row.key));
  const toggle = (key) =>
    setSelected((previous) =>
      previous.includes(key) ? previous.filter((id) => id !== key) : [...previous, key]
    );

  return (
    <Box className="minimals-table">
{toolbar && <Box className="minimals-table-toolbar">{toolbar}</Box>}
      <TableContainer>
        <Table {...props}>
          {head &&
            cloneElement(
              head,
              {},
              <TableRow>
                <TableCell padding="checkbox">
                  <Checkbox
                    checked={allSelected}
                    indeterminate={
                      !allSelected && visible.some((row) => selected.includes(row.key))
                    }
                    inputProps={{ 'aria-label': 'Select visible rows' }}
                    onChange={() =>
                      setSelected((previous) =>
                        allSelected
                          ? previous.filter((id) => !visible.some((row) => row.key === id))
                          : [...new Set([...previous, ...visible.map((row) => row.key)])]
                      )
                    }
                  />
                </TableCell>
                {Children.toArray(headerRow?.props.children).map((cell, index) =>
                  cloneElement(
                    cell,
                    {},
                    textOf(cell) === 'Actions' ? (
                      cell.props.children
                    ) : (
                      <TableSortLabel
                        active={sort.column === index}
                        direction={sort.column === index ? sort.direction : 'asc'}
                        onClick={() =>
                          setSort({
                            column: index,
                            direction:
                              sort.column === index && sort.direction === 'asc' ? 'desc' : 'asc',
                          })
                        }
                      >
                        {cell.props.children}
                      </TableSortLabel>
                    )
                  )
                )}
              </TableRow>
            )}
          <TableBody>
            {visible.map((row) =>
              cloneElement(
                row,
                { selected: selected.includes(row.key), hover: true },
                <TableCell padding="checkbox">
                  <Checkbox
                    checked={selected.includes(row.key)}
                    onChange={() => toggle(row.key)}
                    inputProps={{ 'aria-label': `Select ${textOf(cellsOf(row)[0])}` }}
                  />
                </TableCell>,
                row.props.children
              )
            )}
            {!visible.length && (
              <TableRow>
                <TableCell colSpan={Children.count(headerRow?.props.children) + 1} align="center">
                  {emptyMessage}
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </TableContainer>
      <TablePagination
        component="div"
        count={filtered.length}
        page={safePage}
        rowsPerPage={size}
        rowsPerPageOptions={[5, 10, 25]}
        onPageChange={(_, value) => setPage(value)}
        onRowsPerPageChange={(event) => {
          setSize(Number(event.target.value));
          setPage(0);
        }}
      />
    </Box>
  );
}
