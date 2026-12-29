import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { coreApi, type CategoryInput } from '../../../services/financeApi'
import type { Category } from '../../../types/finance'
import { getAuthError } from '../../auth/getAuthError'

interface CategoryFormValues {
  name: string
  type: 'INCOME' | 'EXPENSE'
  parentId: string
}

export function CategoriesPage() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Category | null>(null)
  const [error, setError] = useState('')
  const { data = [], isLoading, isError, refetch } = useQuery({
    queryKey: ['categories'],
    queryFn: () => coreApi.categories(false),
  })
  const { register, handleSubmit, reset, formState: { isSubmitting } } =
    useForm<CategoryFormValues>({
      defaultValues: { name: '', type: 'EXPENSE', parentId: '' },
    })

  const save = useMutation({
    mutationFn: (input: CategoryInput) =>
      editing ? coreApi.updateCategory(editing.id, input) : coreApi.createCategory(input),
    onSuccess: async () => {
      reset()
      setEditing(null)
      await queryClient.invalidateQueries({ queryKey: ['categories'] })
    },
  })
  const archive = useMutation({
    mutationFn: coreApi.archiveCategory,
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['categories'] }),
  })

  const submit = async (values: CategoryFormValues) => {
    setError('')
    try {
      await save.mutateAsync({
        name: values.name.trim(),
        type: values.type,
        parentId: values.parentId || undefined,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the category.'))
    }
  }

  const eligibleParents = data.filter(
    (category) => category.type === 'EXPENSE' && category.id !== editing?.id,
  )

  return (
    <div className="page-container">
      <div className="page-heading"><div><p className="eyebrow">Core tracker</p><h1>Categories</h1></div></div>
      {error && <div className="form-error" role="alert">{error}</div>}
      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit category' : 'Add category'}</h2>
          <form className="standard-form" onSubmit={handleSubmit(submit)}>
            <label htmlFor="category-name">Name</label>
            <input id="category-name" maxLength={100} {...register('name', { required: true })} />
            <label htmlFor="category-type">Type</label>
            <select id="category-type" {...register('type', { required: true })}>
              <option value="EXPENSE">Expense</option>
              <option value="INCOME">Income</option>
            </select>
            <label htmlFor="category-parent">Parent</label>
            <select id="category-parent" {...register('parentId')}>
              <option value="">No parent</option>
              {eligibleParents.map((category) => (
                <option key={category.id} value={category.id}>{category.name}</option>
              ))}
            </select>
            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={isSubmitting || save.isPending}>
                {save.isPending ? 'Saving...' : editing ? 'Save category' : 'Add category'}
              </button>
              {editing && <button type="button" className="secondary-button" onClick={() => { setEditing(null); reset() }}>Cancel</button>}
            </div>
          </form>
        </section>
        <section className="panel">
          <h2>Categories</h2>
          {isLoading ? <div className="loading-state">Loading categories...</div> : null}
          {isError ? <button type="button" className="secondary-button" onClick={() => void refetch()}>Try again</button> : null}
          {data.length === 0 && !isLoading ? <p className="empty-state">No categories yet.</p> : null}
          <div className="record-list">
            {data.map((category) => (
              <article className="record-row" key={category.id}>
                <div><strong>{category.name}</strong><span>{category.type}</span></div>
                <div className="row-actions">
                  <button type="button" onClick={() => {
                    setEditing(category)
                    reset({ name: category.name, type: category.type, parentId: category.parentId ?? '' })
                  }}>Edit</button>
                  <button type="button" onClick={() => {
                    if (window.confirm(`Archive ${category.name}?`)) archive.mutate(category.id)
                  }}>Archive</button>
                </div>
              </article>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}
