import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { deleteJson, getJson, postJson, putJson } from '../api'
import { CrudModal } from '../components/CrudModal'
import { PageHeader } from '../components/PageHeader'
import { Shell } from '../components/Shell'
import { useAuth } from '../context/AuthContext'
import { canMutateEndpoint, getDefaultRouteForRole } from '../utils/rbac'

function getItemId(item, idField) {
  return item?.[idField]
}

export function CardModulePage({
  title,
  subtitle,
  endpoint,
  fallbackItems: _fallbackItems,
  renderCard,
  fields = [],
  idField,
}) {
  const { user } = useAuth()
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [editingItem, setEditingItem] = useState(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const canWrite = canMutateEndpoint(endpoint, user?.role)
  const hasCrud = fields.length > 0 && Boolean(idField) && canWrite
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
        setError(err?.message || 'Unable to load records.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [endpoint])

  const cardItems = useMemo(() => items ?? [], [items])

  const openCreate = () => {
    if (!hasCrud) return
    setEditingItem(null)
    setDialogOpen(true)
  }

  const openEdit = (item) => {
    if (!hasCrud) return
    setEditingItem(item)
    setDialogOpen(true)
  }

  const closeDialog = () => {
    setDialogOpen(false)
    setEditingItem(null)
  }

  const handleSubmit = async (payload) => {
    try {
      if (editingItem && hasCrud) {
        const id = getItemId(editingItem, idField)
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
    if (!hasCrud) return
    const id = getItemId(item, idField)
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

  return (
    <Shell
      title={title}
      subtitle={subtitle}
      toolbar={<Link className="primary-btn" to={dashboardRoute}>Back to Dashboard</Link>}
    >
      <PageHeader
        title={`${title} Grid`}
        breadcrumb={`Home / ${title}`}
        subtitle={subtitle}
        searchPlaceholder={`Search ${title.toLowerCase()}...`}
        actions={(
          <>
            <button type="button" className="ghost-btn">Export</button>
            {hasCrud ? <button type="button" className="primary-btn" onClick={openCreate}>Add New</button> : null}
          </>
        )}
      />

      <section className="panel">
        <div className="panel-head">
          <h3>{title} Grid</h3>
          <span>{loading ? 'Loading...' : `${cardItems.length} records`}</span>
        </div>
        {cardItems.length === 0 ? (
          <div className="notice-item notice-empty">
            <div>
              <strong>{loading ? 'Loading records...' : error || 'No records yet.'}</strong>
              {!loading && !error ? <p>Add a new record to get started.</p> : null}
            </div>
          </div>
        ) : (
          <div className="card-grid">
            {cardItems.map((item) => renderCard(item, {
              onEdit: hasCrud ? () => openEdit(item) : undefined,
              onDelete: hasCrud ? () => handleDelete(item) : undefined,
            }))}
          </div>
        )}
      </section>

      {hasCrud ? (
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
