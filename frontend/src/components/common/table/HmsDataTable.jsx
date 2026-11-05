import './HmsDataTable.css';

import { useMemo, useState, useEffect, useCallback } from 'react';

import MoreVertIcon from '@mui/icons-material/MoreVert';
import { menuItemClasses } from '@mui/material/MenuItem';
import {
  Box,
  Card,
  Table,
  Button,
  Avatar,
  Toolbar,
  Popover,
  TableRow,
  Checkbox,
  MenuList,
  MenuItem,
  TableBody,
  TableHead,
  TableCell,
  Typography,
  IconButton,
  TableContainer,
  TableSortLabel,
  TablePagination,
} from '@mui/material';

import { Label } from 'src/components/label';
import { Iconify } from 'src/components/iconify';
import { Scrollbar } from 'src/components/scrollbar';
import { matchesSearch } from 'src/components/search/search';
import { usePageSearch } from 'src/components/search/PageSearchContext';

const visuallyHidden = {
  border: 0,
  margin: -1,
  padding: 0,
  width: '1px',
  height: '1px',
  overflow: 'hidden',
  position: 'absolute',
  whiteSpace: 'nowrap',
  clip: 'rect(0 0 0 0)',
};

function emptyRows(page, rowsPerPage, arrayLength) {
  return page ? Math.max(0, (1 + page) * rowsPerPage - arrayLength) : 0;
}

function descendingComparator(a, b, orderBy) {
  if (b[orderBy] < a[orderBy]) return -1;
  if (b[orderBy] > a[orderBy]) return 1;
  return 0;
}

function getComparator(order, orderBy) {
  return order === 'desc'
    ? (a, b) => descendingComparator(a, b, orderBy)
    : (a, b) => -descendingComparator(a, b, orderBy);
}

function HmsDataTable({
  title = 'Table',
  createLabel = 'New item',
  searchPlaceholder = 'Search...',
  headLabel = [],
  data = [],
  onCreate,
  topContent,
  showCreate = true,
  showAvatar = false,
  showSelection = true,
  onView,
  statusFilterEnabled = false,
  statusOptions = [],
  statusField = 'status',
  searchableField = 'name',
  rowRenderer,
  rowKeyField = 'id',
  actionsMenu,
  onAction,
  rowsPerPageOptions = [5, 10, 25],
  defaultRowsPerPage = 5,
  notFoundMessage,
  emptyMessage,
  filterQuery,
  className,
}) {
  const [selectedPage, setPage] = useState(0);
  const [orderBy, setOrderBy] = useState(headLabel[0]?.id || '');
  const [rowsPerPage, setRowsPerPage] = useState(defaultRowsPerPage);
  const [selected, setSelected] = useState([]);
  const [order, setOrder] = useState('asc');
  const { query } = usePageSearch();
  const filterName = filterQuery ?? query;
  const statusFilter = 'all';
  const [openPopover, setOpenPopover] = useState(null);
  const [popoverRowId, setPopoverRowId] = useState(null);



  const dataFiltered = useMemo(() => {
    let filtered = data;
    if (statusFilterEnabled && statusFilter !== 'all') {
      filtered = filtered.filter((item) => item[statusField] === statusFilter);
    }
    const comparator = getComparator(order, orderBy);
    const stabilized = filtered.map((el, index) => [el, index]);
    stabilized.sort((a, b) => {
      const cmp = comparator(a[0], b[0]);
      if (cmp !== 0) return cmp;
      return a[1] - b[1];
    });
    filtered = stabilized.map((el) => el[0]);
    if (filterName) {
      filtered = filtered.filter((row) => matchesSearch(headLabel.map(column=>row[column.id]), filterName));
    }
    return filtered;
  }, [data, statusFilterEnabled, statusFilter, statusField, order, orderBy, filterName, headLabel]);

  const notFound = !dataFiltered.length && !!filterName;
  const totalCount = dataFiltered.length;
  const page = Math.min(selectedPage, Math.max(0, Math.ceil(totalCount / rowsPerPage) - 1));

  const onSort = useCallback(
    (id) => {
      const isAsc = orderBy === id && order === 'asc';
      setOrder(isAsc ? 'desc' : 'asc');
      setOrderBy(id);
    },
    [order, orderBy]
  );

  const onSelectAllRows = useCallback((checked) => {
    if (checked) {
      setSelected(dataFiltered.map((row) => row[rowKeyField]));
      return;
    }
    setSelected([]);
  }, [dataFiltered, rowKeyField]);

  const onSelectRow = useCallback(
    (inputValue) => {
      setSelected((prev) =>
        prev.includes(inputValue) ? prev.filter((v) => v !== inputValue) : [...prev, inputValue]
      );
    },
    []
  );

  const onResetPage = useCallback(() => setPage(0), []);

  useEffect(() => {
    onResetPage();
  }, [filterName, onResetPage]);

  const onChangePage = useCallback((_, newPage) => setPage(newPage), []);

  const onChangeRowsPerPage = useCallback((event) => {
    setRowsPerPage(parseInt(event.target.value, 10));
    onResetPage();
  }, [onResetPage]);

  const handleOpenPopover = useCallback((event, rowId) => {
    setPopoverRowId(rowId);
    setOpenPopover(event.currentTarget);
  }, []);

  const handleClosePopover = useCallback(() => {
    setOpenPopover(null);
    setPopoverRowId(null);
  }, []);

  const selectedCount = selected.length;
  const colSpan = headLabel.length + (showSelection ? 1 : 0) + (actionsMenu ? 1 : 0);

  return (
    <Box className={className}>
      {topContent}
      <Box sx={{ mb: 5, display: 'flex', alignItems: 'center' }}>
        <Typography variant="h4" sx={{ flexGrow: 1 }}>{title}</Typography>
        {showCreate && onCreate && (
          <Button variant="contained" color="inherit" startIcon={<Iconify icon="mingcute:add-line" />} onClick={onCreate}>
            {createLabel}
          </Button>
        )}
      </Box>

      <Card sx={{ overflow: 'hidden' }}>
{selectedCount > 0 && <Toolbar><Typography variant="subtitle1">{selectedCount} selected</Typography></Toolbar>}

        <Scrollbar>
          <TableContainer sx={{ overflow: 'unset' }}>
            <Table sx={{ minWidth: 800 }}>
              <TableHead>
                <TableRow>
                  {showSelection && (
                    <TableCell padding="checkbox">
                      <Checkbox indeterminate={selectedCount > 0 && selectedCount < dataFiltered.length} checked={dataFiltered.length > 0 && selectedCount === dataFiltered.length} onChange={(event) => onSelectAllRows(event.target.checked)} />
                    </TableCell>
                  )}
                  {headLabel.map((headCell) => (
                    <TableCell key={headCell.id} align={headCell.align || 'left'} sortDirection={orderBy === headCell.id ? order : false} sx={{ width: headCell.width, minWidth: headCell.minWidth }}>
                      <TableSortLabel hideSortIcon active={orderBy === headCell.id} direction={orderBy === headCell.id ? order : 'asc'} onClick={() => onSort(headCell.id)}>
                        {headCell.label}
                        {orderBy === headCell.id && <Box sx={{ ...visuallyHidden }}>{order === 'desc' ? 'sorted descending' : 'sorted ascending'}</Box>}
                      </TableSortLabel>
                    </TableCell>
                  ))}
                  {actionsMenu && <TableCell align="right" />}
                </TableRow>
              </TableHead>
              <TableBody>
                {dataFiltered.slice(page * rowsPerPage, page * rowsPerPage + rowsPerPage).map((row) => {
                  const rowId = row[rowKeyField] || row.id;
                  const isPopoverOpen = openPopover && popoverRowId === rowId;
                  const statusValue = row[statusField];
                  const statusColor = ((statusValue === 'banned' || statusValue === 'expired') && 'error') || ((statusValue === 'pending' || statusValue === 'draft') && 'warning') || 'success';

                  if (rowRenderer) {
                    return rowRenderer({
                      row,
                      rowKey: rowId,
                      showAvatar,
                      selected: selected.includes(rowId),
                      onSelectRow: () => onSelectRow(rowId),
                      onView: onView && (() => onView(row)),
                      onAction,
                      actionsMenu,
                      openPopover,
                      popoverRowId,
                      handleOpenPopover,
                      handleClosePopover,
                      statusField,
                      statusValue,
                      statusColor,
                      headLabel,
                      rowKeyField,
                    });
                  }

                  return (
                    <>
                      <TableRow key={rowId} hover tabIndex={-1} role="checkbox" selected={selected.includes(rowId)}>
                        {showSelection && (
                          <TableCell padding="checkbox">
                            <Checkbox disableRipple checked={selected.includes(rowId)} onChange={() => onSelectRow(rowId)} />
                          </TableCell>
                        )}
                        <TableCell component="th" scope="row">
                          <Box sx={{ gap: 2, display: 'flex', alignItems: 'center' }}>
                            {showAvatar && <Avatar alt={row.name} src={row.avatarUrl} />}
                            {row.name}
                          </Box>
                        </TableCell>
                        {headLabel.map((headCell) => {
                          if (headCell.id === '' || !headCell.id) return null;
                          const cellValue = row[headCell.id];
                          return (
                            <TableCell key={headCell.id} align={headCell.align || 'left'} sx={{ width: headCell.width, minWidth: headCell.minWidth }}>
                              {headCell.render ? headCell.render(cellValue, row) : cellValue}
                            </TableCell>
                          );
                        })}
                        {statusField && (
                          <TableCell>
                            <Label color={statusColor}>{statusValue}</Label>
                          </TableCell>
                        )}
                        <TableCell align="right">
                          {actionsMenu ? (
                            <IconButton onClick={(event) => handleOpenPopover(event, rowId)}>
                              <MoreVertIcon fontSize="small" />
                            </IconButton>
                          ) : null}
                        </TableCell>
                      </TableRow>
                      {actionsMenu && (
                        <Popover
                          open={isPopoverOpen}
                          anchorEl={isPopoverOpen ? openPopover : null}
                          onClose={handleClosePopover}
                          anchorOrigin={{ vertical: 'top', horizontal: 'left' }}
                          transformOrigin={{ vertical: 'top', horizontal: 'right' }}
                        >
                          <MenuList
                            disablePadding
                            sx={{
                              p: 0.5,
                              gap: 0.5,
                              width: 140,
                              display: 'flex',
                              flexDirection: 'column',
                              [`& .${menuItemClasses.root}`]: {
                                px: 1,
                                gap: 2,
                                borderRadius: 0.75,
                                [`&.${menuItemClasses.selected}`]: { bgcolor: 'action.selected' },
                              },
                            }}
                          >
                            {actionsMenu.map((action) => {
                              const isDisabled = action.disabled || (action.permission && !action.permission());
                              return (
                                <MenuItem
                                  key={action.label}
                                  disabled={isDisabled}
                                  onClick={() => {
                                    handleClosePopover();
                                    if (onAction && action.handler) {
                                      action.handler(row);
                                    }
                                  }}
                                  sx={{ color: isDisabled ? 'action.disabled' : undefined, pointerEvents: isDisabled ? 'none' : undefined }}
                                >
                                  {action.icon && <Iconify width={18} icon={action.icon} />}
                                  {action.label}
                                </MenuItem>
                              );
                            })}
                          </MenuList>
                        </Popover>
                      )}
                    </>
                  );
                })}

                {emptyRows(page, rowsPerPage, dataFiltered.length) > 0 && (
                  <TableRow sx={{ height: 68 * emptyRows(page, rowsPerPage, dataFiltered.length) }}>
                    <TableCell colSpan={colSpan} />
                  </TableRow>
                )}

                {notFound && (
                  <TableRow>
                    <TableCell align="center" colSpan={colSpan}>
                      <Box sx={{ py: 15, textAlign: 'center' }}>
                        <Typography variant="h6" sx={{ mb: 1 }}>{notFoundMessage || 'Not found'}</Typography>
                        <Typography variant="body2">
                          No results found for &nbsp;<strong>&quot;{filterName}&quot;</strong>.<br /> Try checking for typos or using complete words.
                        </Typography>
                      </Box>
                    </TableCell>
                  </TableRow>
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Scrollbar>

        <TablePagination component="div" page={page} count={totalCount} rowsPerPage={rowsPerPage} onPageChange={onChangePage} rowsPerPageOptions={rowsPerPageOptions} onRowsPerPageChange={onChangeRowsPerPage} labelRowsPerPage="Rows per page:" />
      </Card>
    </Box>
  );
}

export { emptyRows, HmsDataTable, getComparator, visuallyHidden };
