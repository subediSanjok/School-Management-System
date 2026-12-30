import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { deleteJson, getJson, postJson, putJson } from '../api'
import { CrudModal } from '../components/CrudModal'
import { PageHeader } from '../components/PageHeader'
import { Shell } from '../components/Shell'
import { Table } from '../components/Table'
import { useAuth } from '../context/AuthContext'
import { apiViews, crudSchemas } from '../data/smsData'
import { canMutateEndpoint, getDefaultRouteForRole } from '../utils/rbac'

export function TeachersPage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [editingItem, setEditingItem] = useState(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const endpoint = apiViews.teachers.endpoint
  const title = 'Teachers'
  const subtitle = 'Track faculty assignments, contacts, and availability with create, edit, and delete forms.'
  const columns = apiViews.teachers.columns
  const fields = crudSchemas.teachers.fields
  const idField = crudSchemas.teachers.idField
  const pillIndex = 5
  const canWrite = canMutateEndpoint(endpoint, user?.role)
  const dashboardRoute = getDefaultRouteForRole(user?.role)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    getJson(endpoint)
      .then((data) => {
        if (!active) return
        setItems(Array.isArray(data) ? data : [])
        setError(null)
      })
      .catch((err) => {
        if (!active) return
        setItems([])
        setError(err?.message || 'Unable to load teachers.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [endpoint])

  const rows = useMemo(() => {
    if (typeof apiViews.teachers.map === 'function') {
      return apiViews.teachers.map(items)
    }
    return []
  }, [items])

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
    setDialogOpen(false)
    setEditingItem(null)
  }

  const handleSubmit = async (payload) => {
    try {
      if (editingItem) {
        const id = editingItem?.[idField]
        await putJson(`${endpoint}/${encodeURIComponent(id)}`, payload)
      } else {
        await postJson(endpoint, payload)
      }
      const refreshed = await getJson(endpoint).catch(() => null)
      setItems(Array.isArray(refreshed) ? refreshed : [])
      setError(null)
      closeDialog()
    } catch (err) {
      window.alert(err.message || `Unable to save ${title.toLowerCase()}.`)
    }
  }

  const handleDelete = async (item) => {
    if (!canWrite) return
    const id = item?.[idField]
    if (!window.confirm(`Delete ${id}?`)) {
      return
    }

    try {
      await deleteJson(`${endpoint}/${encodeURIComponent(id)}`)
      const refreshed = await getJson(endpoint).catch(() => null)
      setItems(Array.isArray(refreshed) ? refreshed : [])
      setError(null)
    } catch (err) {
      window.alert(err.message || `Unable to delete ${title.toLowerCase()}.`)
    }
  }

  const handleViewDashboard = (item) => {
    navigate(`/dashboards/teacher/${item.id}`)
  }

  return (
    <Shell
      title={title}
      subtitle={subtitle}
      toolbar={<Link className="primary-btn" to={dashboardRoute}>Back to Dashboard</Link>}
    >
      <PageHeader
        title={title}
        breadcrumb={`Home / ${title}`}
        subtitle={subtitle}
        searchPlaceholder={`Search ${title.toLowerCase()}...`}
        actions={(
          <>
            <button type="button" className="ghost-btn">Export</button>
            {canWrite ? <button type="button" className="primary-btn" onClick={openCreate}>Add New</button> : null}
          </>
        )}
      />

      <section className="panel">
        <div className="panel-head">
          <h3>{title} List</h3>
          <span>{loading ? 'Loading...' : `${items.length} records`}</span>
        </div>
        <Table
          columns={columns}
          rows={rows}
          items={items}
          pillIndex={pillIndex}
          emptyMessage={loading ? 'Loading teachers...' : error || 'No teachers yet.'}
          renderActions={(item) => (
            <>
              <button type="button" className="ghost-btn compact-btn" onClick={() => handleViewDashboard(item)} title="View Teacher Dashboard">Dashboard</button>
              {canWrite ? (
                <>
                  <button type="button" className="ghost-btn compact-btn" onClick={() => openEdit(item)}>Edit</button>
                  <button type="button" className="primary-btn compact-btn danger-btn" onClick={() => handleDelete(item)}>Delete</button>
                </>
              ) : null}
            </>
          )}
        />
      </section>

      {canWrite ? (
        <CrudModal
          open={dialogOpen}
          title={editingItem ? `Edit ${title}` : `Add ${title}`}
          fields={fields}
          item={editingItem}
          submitLabel={editingItem ? 'Update' : 'Create'}
          onClose={closeDialog}
          onSubmit={handleSubmit}
        />
      ) : null}
    </Shell>
  )
}
