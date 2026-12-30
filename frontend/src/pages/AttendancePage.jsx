import { useCallback, useEffect, useMemo, useState } from 'react'
import { deleteJson, getJson, postJson, putJson } from '../api'
import { CrudModal } from '../components/CrudModal'
import { Shell } from '../components/Shell'
import { PageHeader } from '../components/PageHeader'
import { Table } from '../components/Table'
import { StatusPill } from '../components/StatusPill'
import { useAuth } from '../context/AuthContext'
import { crudSchemas } from '../data/smsData'
import { canMutateEndpoint } from '../utils/rbac'

const reportTabs = [
  {
    key: 'classAttendance',
    label: 'Class Attendance',
    endpoint: '/api/attendance',
    columns: ['Class', 'Attendance', 'Remark'],
    pillIndex: -1,
    mapRows: (items) => items.map((item) => [item.className, `${item.attendancePercent}%`, item.remark]),
    idField: crudSchemas.attendance.idField,
    fields: crudSchemas.attendance.fields,
  },
  {
    key: 'studentAttendance',
    label: 'Student Attendance',
    endpoint: '/api/students',
    columns: ['ID', 'Name', 'Class', 'Section', 'Attendance', 'Status'],
    pillIndex: 5,
    mapRows: (items) => items.map((item) => [item.id, item.name, item.className, item.section, `${item.attendancePercent}%`, item.status]),
  },
  {
    key: 'teacherAttendance',
    label: 'Teacher Attendance',
    endpoint: '/api/teacher-attendance',
    columns: ['ID', 'Teacher ID', 'Date', 'Status', 'Time'],
    pillIndex: 3,
    mapRows: (items) => items.map((item) => [item.id, item.teacherId, item.date, item.status, item.time]),
  },
  {
    key: 'staffAttendance',
    label: 'Staff Attendance',
    endpoint: '/api/staff-attendance',
    columns: ['ID', 'Employee ID', 'Date', 'Status', 'Time'],
    pillIndex: 3,
    mapRows: (items) => items.map((item) => [item.id, item.employeeId, item.date, item.status, item.time]),
  },
]

const statusKeys = ['Present', 'Absent', 'Late', 'Halfday', 'Holiday']

export function AttendancePage() {
  const { user } = useAuth()
  const [activeTab, setActiveTab] = useState('classAttendance')
  const [itemsByTab, setItemsByTab] = useState({})
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [rowPerPage, setRowPerPage] = useState(10)
  const [search, setSearch] = useState('')
  const [activeStatus, setActiveStatus] = useState('')
  const [editingItem, setEditingItem] = useState(null)
  const [dialogOpen, setDialogOpen] = useState(false)

  const currentTab = useMemo(
    () => reportTabs.find((tab) => tab.key === activeTab) || reportTabs[0],
    [activeTab],
  )
  const canWrite = Boolean(currentTab.fields && currentTab.idField) && canMutateEndpoint(currentTab.endpoint, user?.role)

  const loadTabData = useCallback(async (tab) => {
    setLoading(true)
    setError(null)
    try {
      const data = await getJson(tab.endpoint)
      setItemsByTab((prev) => ({
        ...prev,
        [tab.key]: Array.isArray(data) ? data : [],
      }))
    } catch (err) {
      setItemsByTab((prev) => ({
        ...prev,
        [tab.key]: [],
      }))
      setError(err?.message || 'Unable to load attendance records.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadTabData(currentTab)
  }, [currentTab, loadTabData])

  const tabItems = itemsByTab[currentTab.key] ?? []
  const allRows = useMemo(() => currentTab.mapRows(tabItems), [currentTab, tabItems])

  const filteredPairs = useMemo(() => {
    const query = search.trim().toLowerCase()
    const pairs = []
    allRows.forEach((row, index) => {
      const text = row.join(' ').toLowerCase()
      const searchMatch = query.length === 0 || text.includes(query)
      const statusMatch = activeStatus.length === 0
        || row.some((cell) => String(cell).toLowerCase() === activeStatus.toLowerCase())
      if (searchMatch && statusMatch) {
        pairs.push({ row, item: tabItems[index] })
      }
    })
    return pairs
  }, [allRows, tabItems, search, activeStatus])

  const displayedPairs = useMemo(() => filteredPairs.slice(0, rowPerPage), [filteredPairs, rowPerPage])
  const displayedRows = displayedPairs.map((pair) => pair.row)
  const displayedItems = displayedPairs.map((pair) => pair.item)

  const openCreate = () => {
    if (!canWrite) return
    setEditingItem(null)
    setDialogOpen(true)
  }

  const openEdit = (item) => {
    if (!canWrite) return
    setEditingItem(item)
    setDialogOpen(true)
  }

  const closeDialog = () => {
    setEditingItem(null)
    setDialogOpen(false)
  }

  const handleSubmit = async (payload) => {
    if (!canWrite) return
    try {
      if (editingItem) {
        const id = editingItem[currentTab.idField]
        await putJson(`${currentTab.endpoint}/${encodeURIComponent(id)}`, payload)
      } else {
        await postJson(currentTab.endpoint, payload)
      }
      await loadTabData(currentTab)
      closeDialog()
    } catch (err) {
      window.alert(err.message || 'Unable to save attendance record.')
    }
  }

  const handleDelete = async (item) => {
    if (!canWrite) return
    const id = item[currentTab.idField]
    if (!window.confirm(`Delete ${id}?`)) {
      return
    }

    try {
      await deleteJson(`${currentTab.endpoint}/${encodeURIComponent(id)}`)
      await loadTabData(currentTab)
    } catch (err) {
      window.alert(err.message || 'Unable to delete attendance record.')
    }
  }

  return (
    <Shell title="Attendance Report" subtitle="Dashboard / Report / Attendance Report">
      <PageHeader
        title="Attendance Report"
        breadcrumb="Dashboard / Report / Attendance Report"
        subtitle="View live attendance records from the database."
        searchPlaceholder="Search attendance records..."
        actions={(
          <>
            <button type="button" className="ghost-btn">Export</button>
            {canWrite ? <button type="button" className="primary-btn" onClick={openCreate}>Add New</button> : null}
          </>
        )}
      />

      <section className="panel report-tabs">
        {reportTabs.map((tab) => (
          <button
            key={tab.key}
            type="button"
            className={`report-tab ${activeTab === tab.key ? 'active' : ''}`}
            onClick={() => {
              setActiveTab(tab.key)
              setActiveStatus('')
              setSearch('')
            }}
          >
            {tab.label}
          </button>
        ))}
      </section>

      <section className="panel report-toolbar">
        <div className="toolbar-left">
          <label className="select-label">
            Row Per Page
            <select value={rowPerPage} onChange={(event) => setRowPerPage(Number(event.target.value))}>
              {[5, 10, 15, 20].map((value) => (
                <option value={value} key={value}>{value}</option>
              ))}
            </select>
          </label>
          <span className="toolbar-meta">Entries</span>
        </div>

        <div className="toolbar-center">
          <div className="status-filter-row">
            {statusKeys.map((status) => (
              <button
                key={status}
                type="button"
                className={`status-pill ${activeStatus === status ? 'active' : ''}`}
                onClick={() => setActiveStatus(activeStatus === status ? '' : status)}
              >
                <StatusPill value={status} />
              </button>
            ))}
          </div>
        </div>

        <div className="toolbar-right">
          <div className="search-box">
            <input
              type="search"
              placeholder="Search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              aria-label="Search attendance"
            />
          </div>
        </div>
      </section>

      <section className="panel">
        <div className="panel-head">
          <h3>{currentTab.label} List</h3>
          <span>{loading ? 'Loading...' : `${filteredPairs.length} records`}</span>
        </div>

        <div className="table-wrap report-table-wrap">
          <Table
            columns={currentTab.columns}
            rows={displayedRows}
            items={displayedItems}
            pillIndex={currentTab.pillIndex}
            emptyMessage={loading ? 'Loading attendance records...' : error || 'No attendance records yet.'}
            renderActions={canWrite ? (item) => (
              <>
                <button type="button" className="ghost-btn compact-btn" onClick={() => openEdit(item)}>Edit</button>
                <button type="button" className="primary-btn compact-btn danger-btn" onClick={() => handleDelete(item)}>Delete</button>
              </>
            ) : undefined}
          />
        </div>
      </section>

      {canWrite ? (
        <CrudModal
          open={dialogOpen}
          title={editingItem ? `Edit ${currentTab.label}` : `Add ${currentTab.label}`}
          fields={currentTab.fields}
          item={editingItem}
          submitLabel={editingItem ? 'Update' : 'Create'}
          onClose={closeDialog}
          onSubmit={handleSubmit}
        />
      ) : null}
    </Shell>
  )
}
