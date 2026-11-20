import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Table from '@mui/material/Table';
import Button from '@mui/material/Button';
import { useState, useCallback } from 'react';
import TableBody from '@mui/material/TableBody';
import Typography from '@mui/material/Typography';
import TableContainer from '@mui/material/TableContainer';
import TablePagination from '@mui/material/TablePagination';

import { _users } from '../../../_mock';
import { TableNoData } from '../table-no-data';
import { UserTableRow } from '../user-table-row';
import { UserTableHead } from '../user-table-head';
import { TableEmptyRows } from '../table-empty-rows';
import { Iconify } from '../../../components/iconify';
import { UserTableToolbar } from '../user-table-toolbar';
import { Scrollbar } from '../../../components/scrollbar';
import { DashboardContent } from '../../../layouts/dashboard';
import { emptyRows, applyFilter, getComparator } from '../utils';
import { matchesSearch } from '../../../components/search/search';
import { usePageSearch } from '../../../components/search/PageSearchContext';

const defaultHeadLabel = [
  { id: 'name', label: 'Name' },
  { id: 'role', label: 'Role' },
  { id: 'isVerified', label: 'Verified', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function UserView({
  title = 'Users',
  createLabel = 'New user',
  searchPlaceholder = 'Search user...',
  headLabel = defaultHeadLabel,
  data = _users,
  onCreate,
  topContent,
  showAvatar = true,
  showVerified = true,
  showStatus = true,
  showCity = false,
  showCreate = true,
  onView,
  onEdit,
  onContinueSetup,
  onRemove,
  onRemoveSelected,
  canContinueSetup,
  extraContent,
}) {
  const table = useTable();
  const { query: filterName } = usePageSearch();
  const dataFiltered = applyFilter({
    inputData: data.filter((item) => matchesSearch(headLabel.map(column=>item[column.id]), filterName)),
    comparator: getComparator(table.order, table.orderBy),
    filterName: '',
  });
  const notFound = !dataFiltered.length && !!filterName;
  const currentPage = Math.min(table.page, Math.max(0, Math.ceil(dataFiltered.length / table.rowsPerPage) - 1));
  return (
    <DashboardContent>
      {topContent}
      <Box
        sx={{
          mb: 5,
          display: 'flex',
          alignItems: 'center',
        }}
      >
        <Typography variant="h4" sx={{ flexGrow: 1 }}>
          {title}
        </Typography>
        {showCreate && (
          <Button
            variant="contained"
            color="inherit"
            startIcon={<Iconify icon="mingcute:add-line" />}
            onClick={onCreate}
          >
            {createLabel}
          </Button>
        )}
      </Box>

      <Card>
{table.selected.length > 0 && <UserTableToolbar numSelected={table.selected.length} onDelete={onRemoveSelected && (() => onRemoveSelected(data.filter((row) => table.selected.includes(row.id)), table.clearSelection))} />}

        <Scrollbar>
          <TableContainer sx={{ overflow: 'unset' }}>
            <Table sx={{ minWidth: 800 }}>
              <UserTableHead
                order={table.order}
                orderBy={table.orderBy}
                rowCount={data.length}
                numSelected={table.selected.length}
                onSort={table.onSort}
                onSelectAllRows={(checked) =>
                  table.onSelectAllRows(
                    checked,
                    data.map((user) => user.id)
                  )
                }
                headLabel={headLabel}
              />
              <TableBody>
                {dataFiltered
                  .slice(
                    currentPage * table.rowsPerPage,
                    currentPage * table.rowsPerPage + table.rowsPerPage
                  )
                  .map((row) => (
                    <UserTableRow
                      key={row.id}
                      row={row}
                      showAvatar={showAvatar}
                      showVerified={showVerified}
                      showStatus={showStatus}
                      showCity={showCity}
                      selected={table.selected.includes(row.id)}
                      onSelectRow={() => table.onSelectRow(row.id)}
                      onView={onView && (() => onView(row))}
                      onEdit={onEdit && (() => onEdit(row))}
                      onContinueSetup={onContinueSetup && canContinueSetup?.(row) ? (() => onContinueSetup(row)) : undefined}
                      onRemove={onRemove && (() => onRemove(row))}
                    />
                  ))}

                <TableEmptyRows
                  height={68}
                  emptyRows={emptyRows(currentPage, table.rowsPerPage, dataFiltered.length)}
                />

                {notFound && <TableNoData searchQuery={filterName} />}
              </TableBody>
            </Table>
          </TableContainer>
        </Scrollbar>

        <TablePagination
          component="div"
          page={currentPage}
          count={dataFiltered.length}
          rowsPerPage={table.rowsPerPage}
          onPageChange={table.onChangePage}
          rowsPerPageOptions={[5, 10, 25]}
          onRowsPerPageChange={table.onChangeRowsPerPage}
        />
      </Card>
      {extraContent}
    </DashboardContent>
  );
}
function useTable() {
  const [page, setPage] = useState(0);
  const [orderBy, setOrderBy] = useState('name');
  const [rowsPerPage, setRowsPerPage] = useState(5);
  const [selected, setSelected] = useState([]);
  const [order, setOrder] = useState('asc');
  const onSort = useCallback(
    (id) => {
      const isAsc = orderBy === id && order === 'asc';
      setOrder(isAsc ? 'desc' : 'asc');
      setOrderBy(id);
    },
    [order, orderBy]
  );
  const onSelectAllRows = useCallback((checked, newSelecteds) => {
    if (checked) {
      setSelected(newSelecteds);
      return;
    }
    setSelected([]);
  }, []);
  const onSelectRow = useCallback(
    (inputValue) => {
      const newSelected = selected.includes(inputValue)
        ? selected.filter((value) => value !== inputValue)
        : [...selected, inputValue];
      setSelected(newSelected);
    },
    [selected]
  );
  const onResetPage = useCallback(() => {
    setPage(0);
  }, []);
  const clearSelection = useCallback(() => setSelected([]), []);
  const onChangePage = useCallback((event, newPage) => {
    setPage(newPage);
  }, []);
  const onChangeRowsPerPage = useCallback(
    (event) => {
      setRowsPerPage(parseInt(event.target.value, 10));
      onResetPage();
    },
    [onResetPage]
  );
  return {
    page,
    order,
    onSort,
    orderBy,
    selected,
    clearSelection,
    rowsPerPage,
    onSelectRow,
    onResetPage,
    onChangePage,
    onSelectAllRows,
    onChangeRowsPerPage,
  };
}
export { UserView, useTable };
