import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { deleteJson, getJson, postJson, putJson } from '../api'
import { CrudModal } from '../components/CrudModal'
import { PageHeader } from '../components/PageHeader'
import { Shell } from '../components/Shell'
import { Table } from '../components/Table'
import { useAuth } from '../context/AuthContext'
import { canMutateEndpoint, getDefaultRouteForRole } from '../utils/rbac'

const menuFields = [
  { name: 'title', label: 'Title' },
  { name: 'description', label: 'Description', type: 'textarea', rows: 4 },
  { name: 'status', label: 'Status', type: 'select', options: ['Active', 'Draft', 'Inactive'] },
]

export function MenuSectionPage({ title, sectionPath }) {
  const { user } = useAuth()
  const sectionPathValue = sectionPath.join(' / ')
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [editingItem, setEditingItem] = useState(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const canWrite = canMutateEndpoint('/api/menu-items', user?.role)
  const dashboardRoute = getDefaultRouteForRole(user?.role)

  const loadItems = useCallback(async () => {
    const data = await getJson('/api/menu-items')
    const sectionItems = Array.isArray(data)
      ? data.filter((item) => item.sectionPath === sectionPathValue)
      : []
    setItems(sectionItems)
    setError(null)
  }, [sectionPathValue])

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    getJson('/api/menu-items')
      .then((data) => {
        if (!active) return
        const sectionItems = Array.isArray(data)
          ? data.filter((item) => item.sectionPath === sectionPathValue)
          : []
        setItems(sectionItems)
        setError(null)
      })
      .catch((err) => {
        if (!active) return
        setItems([])
        setError(err?.message || 'Unable to load records.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [sectionPathValue])

  const rows = useMemo(() => items.map((item) => [item.title, item.description, item.status]), [items])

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
    const body = { ...payload, sectionPath: sectionPathValue }

    try {
      if (editingItem) {
        await putJson(`/api/menu-items/${editingItem.id}`, body)
      } else {
        await postJson('/api/menu-items', body)
      }
      await loadItems()
      closeDialog()
    } catch (err) {
      window.alert(err.message || `Unable to save ${title.toLowerCase()}.`)
    }
  }

  const handleDelete = async (item) => {
    if (!canWrite) return
    if (!window.confirm(`Delete ${item.title}?`)) {
      return
    }

    try {
      await deleteJson(`/api/menu-items/${item.id}`)
      await loadItems()
    } catch (err) {
      window.alert(err.message || `Unable to delete ${title.toLowerCase()}.`)
    }
  }

  return (
    <Shell
      title={title}
      subtitle={sectionPathValue}
      toolbar={<Link className="primary-btn" to={dashboardRoute}>Back to Dashboard</Link>}
    >
      <PageHeader
        title={title}
        breadcrumb={`Home / ${sectionPathValue}`}
        subtitle="Dedicated menu page with persistent create, edit, and delete support."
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
          <h3>{title} Records</h3>
          <span>{loading ? 'Loading...' : `${items.length} records`}</span>
        </div>
        <Table
          columns={['Title', 'Description', 'Status']}
          rows={rows}
          items={items}
          emptyMessage={loading ? 'Loading records...' : error || 'No records yet.'}
          renderActions={canWrite ? (item) => (
            <>
              <button type="button" className="ghost-btn compact-btn" onClick={() => openEdit(item)}>Edit</button>
              <button type="button" className="primary-btn compact-btn danger-btn" onClick={() => handleDelete(item)}>Delete</button>
            </>
          ) : undefined}
        />
      </section>

      {canWrite ? (
        <CrudModal
          open={dialogOpen}
          title={editingItem ? `Edit ${title}` : `Add ${title}`}
          fields={menuFields}
          item={editingItem}
          submitLabel={editingItem ? 'Update' : 'Create'}
          onClose={closeDialog}
          onSubmit={handleSubmit}
        />
      ) : null}
    </Shell>
  )
}
