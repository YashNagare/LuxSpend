import { useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { coreApi } from '../../../services/financeApi'
import { formatDate } from '../../../utils/money'
import type { SearchResourceType } from '../../../types/finance'

const resourceRoutes: Record<SearchResourceType, string> = {
  TRANSACTION: '/transactions',
  ACCOUNT: '/accounts',
  CATEGORY: '/categories',
  INVESTMENT: '/investments',
  GOAL: '/goals',
  SUBSCRIPTION: '/subscriptions',
  CARD: '/cards',
}

export function GlobalSearchPage() {
  const [query, setQuery] = useState('')
  const [searchTerm, setSearchTerm] = useState('')
  const [pageNumber, setPageNumber] = useState(0)
  const search = useQuery({
    queryKey: ['global-search', searchTerm, pageNumber],
    queryFn: () => coreApi.search(searchTerm, pageNumber),
    enabled: searchTerm.trim().length > 0,
  })

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setPageNumber(0)
    setSearchTerm(query.trim())
  }

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Find records</p><h1>Search</h1></div>
      </div>
      <form className="global-search-form" role="search" onSubmit={submit}>
        <label htmlFor="global-search-query">Search accounts, categories, transactions, cards, investments, goals, and subscriptions</label>
        <div>
          <input
            id="global-search-query"
            type="search"
            value={query}
            maxLength={100}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search LuxSpend"
          />
          <button className="primary-button" type="submit" disabled={!query.trim()}>Search</button>
        </div>
      </form>

      {!searchTerm && <section className="panel"><p className="empty-state">Enter a search term to find your records.</p></section>}
      {search.isLoading && <div className="loading-state">Searching...</div>}
      {search.isError && (
        <section className="page-state" role="alert">
          <p>Unable to search LuxSpend.</p>
          <button className="secondary-button" type="button" onClick={() => void search.refetch()}>Try again</button>
        </section>
      )}
      {search.data && search.data.items.length === 0 && (
        <section className="panel"><p className="empty-state">No matching records found.</p></section>
      )}
      {search.data && search.data.items.length > 0 && (
        <div className="search-results">
          {search.data.items.map((result) => (
            <Link className="search-result" key={`${result.resourceType}-${result.id}`} to={resourceRoutes[result.resourceType]}>
              <div>
                <span>{result.resourceType.toLowerCase()}</span>
                <strong>{result.title}</strong>
                {result.context && <p>{result.context}</p>}
              </div>
              {result.date && <time>{formatDate(result.date)}</time>}
            </Link>
          ))}
        </div>
      )}
      {search.data && search.data.totalPages > 1 && (
        <div className="pagination-controls">
          <button className="secondary-button" type="button" disabled={pageNumber === 0} onClick={() => setPageNumber((current) => Math.max(0, current - 1))}>Previous</button>
          <span>Page {search.data.page + 1} of {search.data.totalPages}</span>
          <button className="secondary-button" type="button" disabled={pageNumber + 1 >= search.data.totalPages} onClick={() => setPageNumber((current) => current + 1)}>Next</button>
        </div>
      )}
    </div>
  )
}
